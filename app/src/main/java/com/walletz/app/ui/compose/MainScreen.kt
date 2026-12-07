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

private const val ENTRANCE_REPLAY_DELAY_MS = 150L
private const val PagerKeepAlivePages = 2
internal val TopRowShape = SquircleShape(CornerSize(HigRadius.Card), CornerSize(HigRadius.Card), CornerSize(0.dp), CornerSize(0.dp))
internal val BottomRowShape = SquircleShape(CornerSize(0.dp), CornerSize(0.dp), CornerSize(HigRadius.Card), CornerSize(HigRadius.Card))
internal val ZeroContentPadding = PaddingValues(0.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalletzAppScreen(
    viewModel: WalletzViewModel,
    pendingQuickAction: String? = null,
    onQuickActionConsumed: () -> Unit = {}
) {
    val entranceGateOpen = true
    val context = LocalContext.current
    val haptics = rememberWalletzHaptics()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val busyState = rememberWalletzBusyState()

    // Saldo selalu disensor setiap kali app dibuka (tidak mengingat pilihan terakhir). rememberSaveable
    // menjaga state saat rotasi layar, tapi di-reset ke "disensor" pada tiap launch baru.
    var isBalanceHidden by rememberSaveable { mutableStateOf(true) }
    var headerDateTick by remember { mutableStateOf(DateSyncUtils.nowMillis()) }
    val overlayState = rememberWalletzOverlayState()

    // Setelah Activity dibuat ulang, entitas yang diedit dicari ulang dari data terbaru (menunggu data
    // selesai dimuat). Bila sudah tidak ada (mis. terhapus), sheet-nya ditutup.
    LaunchedEffect(overlayState.editingTransactionId, overlayState.editingTransaction, uiState.isLoading) {
        val id = overlayState.editingTransactionId ?: return@LaunchedEffect
        if (overlayState.editingTransaction != null || uiState.isLoading) return@LaunchedEffect
        val found = uiState.filteredTransactions.firstOrNull { it.id == id }
            ?: uiState.periodTransactions.firstOrNull { it.id == id }
        if (found != null) {
            overlayState.editingTransaction = found
        } else {
            overlayState.showTransactionSheet = false
            overlayState.editingTransactionId = null
        }
    }
    LaunchedEffect(overlayState.editingNeedId, overlayState.editingNeed, uiState.isLoading) {
        val id = overlayState.editingNeedId ?: return@LaunchedEffect
        if (overlayState.editingNeed != null || uiState.isLoading) return@LaunchedEffect
        val found = uiState.needs.firstOrNull { it.id == id }
        if (found != null) {
            overlayState.editingNeed = found
        } else {
            overlayState.showNeedSheet = false
            overlayState.editingNeedId = null
        }
    }

    suspend fun showTimedSnackbar(
        message: String,
        actionLabel: String? = null,
        durationMs: Long = 2_800L
    ): SnackbarResult = kotlinx.coroutines.coroutineScope {
        snackbarHostState.currentSnackbarData?.dismiss()
        val dismissJob = launch {
            delay(durationMs)
            snackbarHostState.currentSnackbarData?.dismiss()
        }
        try {
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Indefinite
            )
        } finally {
            dismissJob.cancel()
        }
    }

    fun showWalletzMessage(text: String) {
        if (shouldUseSnackbar(isWindowOverlayOpen = false)) {
            scope.launch {
                showTimedSnackbar(message = text, durationMs = 2_400L)
            }
        } else {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }

    val pendingDrafts by PendingDraftStore.drafts.collectAsState()
    val draftsLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(context, draftsLifecycleOwner) {
        PendingDraftStore.reload(context)
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                PendingDraftStore.reload(context)
            }
        }
        draftsLifecycleOwner.lifecycle.addObserver(obs)
        onDispose { draftsLifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(pendingQuickAction) {
        when (pendingQuickAction) {
            "com.walletz.app.ACTION_ADD_EXPENSE" -> {
                overlayState.openTransactionSheet(null, com.walletz.app.data.CategoryCatalog.TYPE_EXPENSE)
                onQuickActionConsumed()
            }
            "com.walletz.app.ACTION_ADD_INCOME" -> {
                overlayState.openTransactionSheet(null, com.walletz.app.data.CategoryCatalog.TYPE_INCOME)
                onQuickActionConsumed()
            }
            "com.walletz.app.ACTION_ADD_NEED" -> {
                overlayState.openNeedSheet(null)
                onQuickActionConsumed()
            }
        }
    }

    var isEntered by rememberSaveable { mutableStateOf(false) }
    var isReplayEntrance by remember { mutableStateOf(false) }
    var skipNextReplay by remember { mutableStateOf(false) }
    LaunchedEffect(isEntered, entranceGateOpen) {
        if (!isEntered && entranceGateOpen) {
            androidx.compose.runtime.withFrameNanos { }
            kotlinx.coroutines.delay(if (isReplayEntrance) ENTRANCE_REPLAY_DELAY_MS else 20L)
            isReplayEntrance = false
            isEntered = true
        }
    }

    var listEntered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isEntered, uiState.isLoading) {
        if (isEntered && !uiState.isLoading && !listEntered) {
            androidx.compose.runtime.withFrameNanos { }
            listEntered = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                skipNextReplay = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Sensor ulang saldo setiap kali user kembali ke app dari background (recents/launcher).
    // Dilewati saat kembali dari file picker export/import: flow itu menandai skipNextReplay.
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wasStopped = true
                Lifecycle.Event.ON_START -> {
                    if (wasStopped && !skipNextReplay) isBalanceHidden = true
                    wasStopped = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pagerState = rememberPagerState(
        initialPage = if (uiState.isNeedsTab) 2 else 0,
        pageCount = { 3 }
    )
    var visitedPageMask by rememberSaveable { mutableStateOf(1 shl pagerState.currentPage) }
    LaunchedEffect(pagerState.currentPage, pagerState.targetPage) {
        val nextMask = visitedPageMask or (1 shl pagerState.currentPage) or (1 shl pagerState.targetPage)
        if (nextMask != visitedPageMask) {
            visitedPageMask = nextMask
        }
    }
    val isHomeEntered = isEntered && (visitedPageMask and (1 shl 0)) != 0
    val isTxListEntered = listEntered && (visitedPageMask and (1 shl 1)) != 0
    val isNeedsListEntered = listEntered && (visitedPageMask and (1 shl 2)) != 0

    LaunchedEffect(uiState.isNeedsTab, uiState.isLoading) {
        if (uiState.isLoading) return@LaunchedEffect
        val targetPage = when {
            uiState.isNeedsTab -> 2
            pagerState.currentPage == 2 -> 0
            else -> pagerState.currentPage
        }
        if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(page = targetPage)
        }
    }

    LaunchedEffect(pagerState.settledPage, uiState.isLoading) {
        if (uiState.isLoading) return@LaunchedEffect
        val isNeeds = pagerState.settledPage == 2
        if (uiState.isNeedsTab != isNeeds) {
            viewModel.setTabNeeds(isNeeds)
        }
    }

    LaunchedEffect(pagerState.isScrollInProgress, uiState.needs.size) {
        if (!pagerState.isScrollInProgress &&
            kotlin.math.abs(pagerState.currentPageOffsetFraction) > 0.001f
        ) {
            pagerState.animateScrollToPage(
                page = pagerState.currentPage,
                animationSpec = WalletzMotion.glide()
            )
        }
    }

    var lastPagerTarget by remember { mutableStateOf(pagerState.targetPage) }
    var pageChangeFromTabTap by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.targetPage) {
        if (pagerState.targetPage != lastPagerTarget) {
            lastPagerTarget = pagerState.targetPage
            if (pageChangeFromTabTap) {
                pageChangeFromTabTap = false
            } else if (pagerState.isScrollInProgress) {
                haptics.tick()
            }
        }
    }

    val rowContextMenuState = remember { RowContextMenuState() }
    val contextMenuBlur = animateFloatAsState(
        targetValue = if (rowContextMenuState.visible) 1f else 0f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.smooth(),
        label = "context_menu_blur"
    )
    val overlayDim = remember { Animatable(0f) }
    LaunchedEffect(overlayState, rowContextMenuState) {
        snapshotFlow { overlayState.isAnyOverlayOpen || rowContextMenuState.visible }
            .distinctUntilChanged()
            .collect { open ->
                overlayDim.animateTo(
                    targetValue = if (open) 1f else 0f,
                    animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.smooth()
                )
            }
    }

    val sheetPresentation = remember { SheetPresentationState() }

    val undoLabel by rememberUpdatedState(stringResource(R.string.btn_undo))

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                headerDateTick = DateSyncUtils.nowMillis()
                viewModel.refreshClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                headerDateTick = DateSyncUtils.nowMillis()
                viewModel.refreshClock()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(headerDateTick) {
        val nextMidnight = DateSyncUtils.getPeriodBounds(DateSyncUtils.nowMillis(), DateSyncUtils.PeriodUnit.DAY).second
        delay((nextMidnight - DateSyncUtils.nowMillis()).coerceAtLeast(1_000L) + 500L)
        headerDateTick = DateSyncUtils.nowMillis()
        viewModel.refreshClock()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WalletzViewModel.UiEvent.ShowMessage -> {
                    showWalletzMessage(event.message)
                }
                is WalletzViewModel.UiEvent.ShowUndoTransactions -> {
                    event.deleted.firstOrNull()?.let {
                        overlayState.lastDeletedTx = it to System.currentTimeMillis()
                    }
                    launch {
                        val res = showTimedSnackbar(
                            message = event.message,
                            actionLabel = undoLabel,
                            durationMs = 2_800L
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            overlayState.lastDeletedTx = null
                            viewModel.restoreTransactions(event.deleted, event.needToRefulfill)
                        }
                    }
                }
                is WalletzViewModel.UiEvent.ShowUndoNeed -> {
                    overlayState.lastDeletedNeed = event.deleted to System.currentTimeMillis()
                    launch {
                        val res = showTimedSnackbar(
                            message = event.message,
                            actionLabel = undoLabel,
                            durationMs = 2_800L
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            overlayState.lastDeletedNeed = null
                            viewModel.restoreNeed(event.deleted)
                        }
                    }
                }
                is WalletzViewModel.UiEvent.ShowInsufficientBalance -> {
                    overlayState.insufficientBalanceDialogData = event
                }
            }
        }
    }

    val exportDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busyState.track(context.getString(R.string.busy_exporting)) {
                    viewModel.exportDocxTo(
                        uri = uri,
                        successMsg = context.getString(R.string.msg_docx_exported),
                        errorMsg = context.getString(R.string.err_io_write)
                    ).join()
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busyState.track(context.getString(R.string.busy_exporting)) {
                    viewModel.exportCsvTo(
                        uri = uri,
                        successMsg = context.getString(R.string.msg_csv_exported),
                        errorMsg = context.getString(R.string.err_io_write)
                    ).join()
                }
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                var tooLarge = false
                val parsed = busyState.track(context.getString(R.string.busy_importing)) {
                    val content = try {
                        withContext(Dispatchers.IO) {
                            val stream = context.contentResolver.openInputStream(uri)
                                ?: throw IOException("InputStream null")
                            stream.use { CsvBackupUtils.readTextLimited(it) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: CsvBackupUtils.CsvTooLargeException) {
                        tooLarge = true
                        null
                    } catch (_: Exception) {
                        null
                    }
                    content?.let {
                        withContext(Dispatchers.Default) {
                            viewModel.previewCsvImport(it)
                        }
                    }
                }

                if (tooLarge) {
                    showWalletzMessage(context.getString(R.string.err_csv_too_large))
                    return@launch
                }

                if (parsed == null) {
                    showWalletzMessage(context.getString(R.string.err_io_read))
                    return@launch
                }

                if (parsed.totalValidCount == 0) {
                    showWalletzMessage(context.getString(R.string.msg_csv_empty_or_invalid))
                    return@launch
                }
                overlayState.pendingCsvImport = parsed
            }
        }
    }

    fun togglePrivacy() {
        isBalanceHidden = !isBalanceHidden
    }

    // Shake-to-Undo (Transaction OR Need deleted within 8s) OR custom ShakeAction from Motion Lab
    RememberShakeDetector(
        onShake = {
            val now = System.currentTimeMillis()
            val recentTx = overlayState.lastDeletedTx?.takeIf { now - it.second <= 8_000L }
            val recentNeed = overlayState.lastDeletedNeed?.takeIf { now - it.second <= 8_000L }
            if (recentTx != null || recentNeed != null) {
                haptics.confirm()
                overlayState.showShakeUndoDialog = true
            } else {
                when (MotionLabStore.config.shakeAction) {
                    ShakeAction.HIDE_BALANCE -> {
                        haptics.soft()
                        togglePrivacy()
                    }
                    ShakeAction.QUICK_EXPENSE -> {
                        haptics.confirm()
                        overlayState.openTransactionSheet(null, CategoryCatalog.TYPE_EXPENSE)
                    }
                    ShakeAction.OFF -> Unit
                }
            }
        }
    )

    var isTabBarMinimized by remember { mutableStateOf(false) }
    val overviewListState = rememberLazyListState()
    val txListState = rememberLazyListState()
    val needsListState = rememberLazyListState()
    val backdrop = rememberGlassBackdrop()
    val cardsBackdrop = rememberGlassBackdrop()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    // Pergeseran cahaya dinamis Liquid Glass: gabungkan scroll list + kemiringan gyroscope (nonaktif saat Reduce Motion).
    val tiltLightShift = rememberTiltLightShift()
    val lightShiftState = remember(pagerState, overviewListState, txListState, needsListState, tiltLightShift) {
        derivedStateOf {
            if (WalletzMotion.isReduced) {
                0f
            } else {
                val activeList = when (pagerState.currentPage) { 0 -> overviewListState; 1 -> txListState; else -> needsListState }
                val raw = activeList.firstVisibleItemIndex * 180f + activeList.firstVisibleItemScrollOffset
                val scrollShift = sin((raw / 320f).toDouble()).toFloat() * 0.45f
                (scrollShift + tiltLightShift.value * 0.65f).coerceIn(-1f, 1f)
            }
        }
    }
    val headerPullState = remember { mutableFloatStateOf(0f) }
    val pullRefresh = remember(viewModel) { IosPullRefreshState { viewModel.refreshClock() } }
    val iosOverscrollFactory = rememberIosOverscrollFactory(headerPullState, pullRefresh)
    val fabAnchor = remember { MorphAnchorState() }
    val rootHolder = remember { CoordsHolder() }
    val fabHolder = remember { CoordsHolder() }
    fun captureFabAnchor() {
        val root = rootHolder.coords
        val fab = fabHolder.coords
        fabAnchor.rect = if (root?.isAttached == true && fab?.isAttached == true) {
            root.localBoundingBoxOf(fab)
        } else {
            null
        }
    }
    CompositionLocalProvider(
        LocalSheetPresentation provides sheetPresentation,
        LocalRowContextMenu provides rowContextMenuState,
        LocalWalletzBackdrop provides backdrop,
        LocalWalletzCardsBackdrop provides cardsBackdrop,
        LocalGlassLightShiftState provides lightShiftState,
        LocalFabMorphAnchor provides fabAnchor,
        LocalHeaderPullOffset provides headerPullState,
        LocalOverscrollFactory provides iosOverscrollFactory
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootHolder.coords = it }
    ) {
        // Pure black backdrop behind the shrinking screen when a large sheet is open so the back card edges float cleanly.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = sheetPresentation.depth.coerceIn(0f, 1f) }
                .background(Color.Black)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val sd = sheetPresentation.depth.coerceIn(0f, 1f)
                    applyScreenBackdrop(overlayDim.value, sd)
                    if (contextMenuBlur.value > 0.005f) {
                        applyBackdropBlur(contextMenuBlur.value, 14f)
                    }
                }
                .drawWithContent {
                    drawContent()
                    val sd = sheetPresentation.depth.coerceIn(0f, 1f)
                    if (sd > 0.005f) {
                        val r = (HigRadius.BackCard * sd).toPx()
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.16f * sd),
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
        ) {
        // T2: Dual backdrop. controlsBackdrop menyampling wallpaper + list (untuk tab bar, FAB, header capsule, sheet, dialog).
        // cardsBackdrop menyampling wallpaper saja (untuk BalanceHighlightCard yang ada di dalam layer ini).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSource(backdrop)
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSource(cardsBackdrop)
                .background(WalletzColors.MonoSurfaceElevated)
        )
        Box(modifier = Modifier.fillMaxSize()) {
        val headerSpacerDp = with(density) { headerHeightPx.toDp() }
        val statusBarTopPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
        val pagerTopSafePadding = statusBarTopPadding + HigSpace.Base + headerSpacerDp + HigSpace.Micro
        val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val pagerBottomSafePadding = navBarBottomPadding + HigSpace.Tight + HigSize.TabBar + HigSpace.Card
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(
                    start = HigSpace.Card,
                    end = HigSpace.Card
                )
        ) {



            LaunchedEffect(pagerState.currentPage) {
                isTabBarMinimized = false
            }
            LaunchedEffect(pagerState.currentPage, overviewListState, txListState, needsListState) {
                val activeState = when (pagerState.currentPage) {
                    0 -> overviewListState
                    1 -> txListState
                    else -> needsListState
                }
                var prevIndex = activeState.firstVisibleItemIndex
                var prevOffset = activeState.firstVisibleItemScrollOffset
                snapshotFlow { activeState.firstVisibleItemIndex to activeState.firstVisibleItemScrollOffset }
                    .collect { (idx, off) ->
                        if (idx == 0 && off <= 8) {
                            isTabBarMinimized = false
                        } else {
                            val delta = if (idx != prevIndex) {
                                if (idx > prevIndex) 100 else -100
                            } else {
                                off - prevOffset
                            }
                            if (delta > 14) {
                                isTabBarMinimized = true
                            } else if (delta < -14) {
                                isTabBarMinimized = false
                            }
                        }
                        prevIndex = idx
                        prevOffset = off
                    }
            }

            // Scroll edge effect (soft): tepi atas/bawah area list memudar hanya saat ada konten yang tergulir di baliknya.
            val edgeListState = when (pagerState.currentPage) {
                0 -> overviewListState
                1 -> txListState
                else -> needsListState
            }
            // Animatable dibaca saat draw/layer saja, jadi flip canScroll tidak merekomposisi layar.
            val edgeTopFade = remember { Animatable(0f) }
            val edgeBottomFade = remember { Animatable(0f) }
            LaunchedEffect(edgeListState) {
                launch {
                    snapshotFlow { edgeListState.canScrollBackward }.collect { can ->
                        edgeTopFade.animateTo(if (can) 1f else 0f, WalletzMotion.exit(160))
                    }
                }
                launch {
                    snapshotFlow { edgeListState.canScrollForward }.collect { can ->
                        edgeBottomFade.animateTo(if (can) 1f else 0f, WalletzMotion.exit(160))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .softScrollEdges(
                        topFade = { edgeTopFade.value },
                        bottomFade = { edgeBottomFade.value }
                    )
            ) {
                LaunchedEffect(
                    uiState.periodMode,
                    uiState.typeFilter,
                    uiState.categoryFilter,
                    uiState.walletFilter
                ) {
                    if (txListState.firstVisibleItemIndex > 0 || txListState.firstVisibleItemScrollOffset > 0) {
                        txListState.animateScrollToItem(0)
                    }
                }

                val currentDayStart = remember(headerDateTick) { dayStartMillis(headerDateTick) }
                val yesterdayDayStart = remember(currentDayStart) { dayStartMillis(currentDayStart - 1L) }

                val newTxIds = rememberNewItemIds(
                    ids = uiState.filteredTransactionIds,
                    resetKey = listOf(
                        uiState.periodMode, uiState.typeFilter,
                        uiState.categoryFilter, uiState.walletFilter, uiState.isNeedsTab, uiState.isLoading
                    )
                )

                val txPane = listPaneOf(uiState.isLoading, uiState.filteredTransactions.isEmpty())
                val needsPane = listPaneOf(uiState.isLoading, uiState.needs.isEmpty())

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = true,
                    beyondViewportPageCount = PagerKeepAlivePages,
                    pageSpacing = HigSpace.Base,
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = WalletzMotion.glide()
                    )
                ) { page ->
                    when (page) {
                        0 -> OverviewPagerPage(
                            uiState = uiState,
                            overviewListState = overviewListState,
                            isBalanceHidden = isBalanceHidden,
                            isHomeEntered = isHomeEntered,
                            topContentPadding = pagerTopSafePadding,
                            bottomContentPadding = pagerBottomSafePadding,
                            onTogglePrivacy = {
                                when (MotionLabStore.config.balanceTapAction) {
                                    BalanceTapAction.HIDE_BALANCE -> togglePrivacy()
                                    BalanceTapAction.COPY_BALANCE -> {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("balance", CurrencyUtils.formatRupiah(uiState.balanceSummary.balance)))
                                        showWalletzMessage(context.getString(R.string.msg_amount_copied))
                                    }
                                }
                            },
                            onToggleWallet = viewModel::toggleWalletFilter,
                            onOpenManagePockets = { overlayState.showManagePocketsSheet = true },
                            onOpenStats = { overlayState.showStatsSheet = true },
                            onSeeAllTransactions = {
                                scope.launch { pagerState.animateScrollToPage(1) }
                                viewModel.setTabNeeds(false)
                            },
                            pendingDrafts = pendingDrafts,
                            onSaveDraft = { draft ->
                                viewModel.saveTransaction(
                                    existingId = null,
                                    existingTransferGroupId = null,
                                    title = draft.title,
                                    amount = draft.amount,
                                    type = draft.type,
                                    category = draft.category,
                                    note = draft.rawSourceApp,
                                    timestamp = draft.timestamp,
                                    needId = null,
                                    walletSource = draft.walletSource,
                                    savedMsg = context.getString(R.string.msg_tx_saved),
                                    filtersAdjustedMsg = context.getString(R.string.msg_tx_saved_filters_adjusted)
                                )
                                PendingDraftStore.removeDraft(context, draft.id)
                            },
                            onEditDraft = { draft ->
                                PendingDraftStore.removeDraft(context, draft.id)
                                overlayState.openTransactionSheet(
                                    TransactionEntity(
                                        id = 0L,
                                        title = draft.title,
                                        amount = draft.amount,
                                        type = draft.type,
                                        category = draft.category,
                                        note = draft.rawSourceApp,
                                        timestamp = draft.timestamp,
                                        walletSource = draft.walletSource
                                    )
                                )
                            },
                            onDismissDraft = { draft ->
                                PendingDraftStore.removeDraft(context, draft.id)
                            },
                            onLongPressBalance = { overlayState.showBalanceContextMenu = true },
                            recentDeltaAmount = overlayState.recentDeltaAmount,
                            recentDeltaKey = overlayState.recentDeltaKey
                        )
                        1 -> TransactionsPagerPage(
                            txPane = txPane,
                            txListState = txListState,
                            backdrop = backdrop,
                            txDayGroups = uiState.txDayGroups,
                            periodMode = uiState.periodMode,
                            activeMonthAnchorMillis = uiState.activeMonthAnchorMillis,
                            onTogglePeriod = {
                                if (uiState.periodMode == com.walletz.app.ui.PeriodMode.CURRENT_MONTH) {
                                    viewModel.setPeriodAll()
                                } else {
                                    viewModel.setPeriodCurrentMonth()
                                }
                            },
                            canStepMonthForward = uiState.canStepMonthForward,
                            canStepMonthBackward = uiState.canStepMonthBackward,
                            onStepMonth = viewModel::stepMonth,
                            restoreCount = uiState.restoreCount,
                            walletFilterActive = uiState.walletFilter != null || uiState.pockets.size <= 1,
                            newTxIds = newTxIds,
                            currentDayStart = currentDayStart,
                            yesterdayDayStart = yesterdayDayStart,
                            isTxListEntered = isTxListEntered,
                            topContentPadding = pagerTopSafePadding,
                            bottomContentPadding = pagerBottomSafePadding,
                            onAddTransaction = {
                                fabAnchor.rect = null
                                overlayState.openTransactionSheet(null)
                            },
                            onEditTransaction = { tx ->
                                overlayState.openTransactionSheet(tx)
                            },
                            onDuplicateTransaction = { tx ->
                                overlayState.openTransactionSheet(
                                    tx.copy(id = 0L, transferGroupId = null, timestamp = DateSyncUtils.nowMillis())
                                )
                            },
                            onCopyTransactionAmount = { tx ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("amount", CurrencyUtils.formatRupiah(tx.amount)))
                                showWalletzMessage(context.getString(R.string.msg_amount_copied))
                            },
                            onRequestDeleteTransaction = { tx ->
                                overlayState.pendingDeleteTransaction = tx
                            },
                            onOpenReceipt = { tx, rect ->
                                overlayState.receiptTx = tx
                                overlayState.receiptAnchor = rect
                            }
                        )
                        else -> NeedsPagerPage(
                            needsPane = needsPane,
                            needsListState = needsListState,
                            backdrop = backdrop,
                            needs = uiState.needs,
                            unfulfilledNeedsTotal = uiState.unfulfilledNeedsTotal,
                            restoreCount = uiState.restoreCount,
                            isNeedsListEntered = isNeedsListEntered,
                            topContentPadding = pagerTopSafePadding,
                            bottomContentPadding = pagerBottomSafePadding,
                            onAddNeed = {
                                fabAnchor.rect = null
                                overlayState.openNeedSheet(null)
                            },
                            onToggleNeed = viewModel::toggleNeed,
                            onEditNeed = { need ->
                                overlayState.openNeedSheet(need)
                            },
                            onRequestDeleteNeed = { need ->
                                overlayState.pendingDeleteNeed = need
                            }
                        )
                    }
                }
                IosPullRefreshIndicator(
                    state = pullRefresh,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = pagerTopSafePadding)
                )
            }
        }

        }
        }

        WalletzBusyOverlay(state = busyState)

        val activeHeaderListState = when (pagerState.targetPage) {
            0 -> overviewListState
            1 -> txListState
            else -> needsListState
        }
        val headerCollapse = rememberCollapseProgress(activeHeaderListState, collapseDistance = 44.dp)
        // Progressive scroll-edge veil di belakang status bar + header (iOS 26 scrollEdgeEffect)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .height(84.dp)
                .graphicsLayer { alpha = headerCollapse.value }
                .background(
                    Brush.verticalGradient(
                        0f to WalletzColors.MonoSurfaceElevated.copy(alpha = 0.96f),
                        0.68f to WalletzColors.MonoSurfaceElevated.copy(alpha = 0.80f),
                        1f to Color.Transparent
                    )
                )
        )

        // T2: Header (dengan GlassActionGroup) berada sebagai sibling di ATAS controlsBackdrop agar tidak self-sampling.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(
                    start = HigSpace.Card,
                    end = HigSpace.Card,
                    top = HigSpace.Base
                )
                .onSizeChanged { headerHeightPx = it.height }
                .staggeredEntrance(
                    visible = isEntered,
                    index = 0,
                    durationMs = 340,
                    offsetYDp = (-14).dp
                )
        ) {
            WalletzHeader(
                pageIndex = pagerState.targetPage,
                fabHolder = fabHolder,
                collapseProgress = headerCollapse,
                actions = HeaderActions(
                    onAdd = {
                        captureFabAnchor()
                        if (pagerState.targetPage == 2) {
                            overlayState.openNeedSheet(null)
                        } else {
                            overlayState.openTransactionSheet(null)
                        }
                    },
                    onOpenMoreMenu = { overlayState.showMoreMenu = true },
                    onOpenStats = { overlayState.showStatsSheet = true },
                    onOpenSettings = { overlayState.showSettingsSheet = true },
                    onToggleTheme = {
                        ThemePreferenceStore.toggle(context, WalletzColors.isDark)
                    },
                    onResetThemeToSystem = {
                        ThemePreferenceStore.resetToSystem(context)
                        showWalletzMessage(context.getString(R.string.msg_theme_system))
                    },
                    onScrollToTop = {
                        scope.launch {
                            when (pagerState.currentPage) {
                                0 -> overviewListState.animateScrollToItem(0)
                                1 -> txListState.animateScrollToItem(0)
                                2 -> needsListState.animateScrollToItem(0)
                            }
                        }
                    },
                )
            )
        }

        // Bottom scroll-edge veil: melarutkan konten sebelum menyentuh tombol navigasi 3-tombol Android / area bawah tab bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + HigSize.TabBar + HigSpace.Section)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to WalletzColors.MonoSurfaceElevated.copy(alpha = 0.72f),
                        0.82f to WalletzColors.MonoSurfaceElevated.copy(alpha = 0.94f),
                        1f to WalletzColors.MonoSurfaceElevated
                    )
                )
        )

        WalletzBottomBarArea(
            backdrop = backdrop,
            pagerState = pagerState,
            isTabBarMinimized = isTabBarMinimized,
            fabHolder = fabHolder,
            onQuickAdd = {
                captureFabAnchor()
                if (pagerState.targetPage == 2) {
                    overlayState.openNeedSheet(null)
                } else {
                    overlayState.openTransactionSheet(null)
                }
            },
            onPitStopSelect = { txType ->
                captureFabAnchor()
                overlayState.openTransactionSheet(null, txType)
            },
            onTabSelected = { idx ->
                pageChangeFromTabTap = true
                viewModel.setTabNeeds(idx == 2)
            },
            onReselectTab = { idx ->
                scope.launch {
                    when (idx) {
                        0 -> overviewListState.animateScrollToItem(0)
                        1 -> txListState.animateScrollToItem(0)
                        2 -> needsListState.animateScrollToItem(0)
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        }

        val currentSnack = snackbarHostState.currentSnackbarData
        LaunchedEffect(currentSnack) {
            if (currentSnack != null) {
                val timeoutMs = when (currentSnack.visuals.duration) {
                    SnackbarDuration.Short -> 2500L
                    SnackbarDuration.Long -> 10000L
                    SnackbarDuration.Indefinite -> Long.MAX_VALUE
                }
                if (timeoutMs != Long.MAX_VALUE) {
                    delay(timeoutMs)
                    currentSnack.dismiss()
                }
            }
        }

        GlassSnackbar(
            visible = currentSnack != null,
            message = currentSnack?.visuals?.message.orEmpty(),
            backdrop = backdrop,
            actionLabel = currentSnack?.visuals?.actionLabel,
            onAction = { currentSnack?.performAction() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = HigSpace.Tight)
        )

        WalletzOverlaysHost(
            backdrop = backdrop,
            uiState = uiState,
            overlayState = overlayState,
            viewModel = viewModel,
            isBalanceHidden = isBalanceHidden,
            onTogglePrivacy = ::togglePrivacy,
            onShowMessage = ::showWalletzMessage,
            onLaunchCsvExport = { filename ->
                skipNextReplay = true
                exportCsvLauncher.launch(filename)
            },
            onLaunchDocxExport = { filename ->
                skipNextReplay = true
                exportDocxLauncher.launch(filename)
            },
            onLaunchCsvImport = {
                skipNextReplay = true
                importCsvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv"))
            }
        )
    }
}
}
