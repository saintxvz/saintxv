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

@Stable
internal class WalletzOverlayState(
    editingTransactionIdState: MutableState<Long?>,
    editingTransactionState: MutableState<TransactionEntity?>,
    showTransactionSheetState: MutableState<Boolean>,
    editingNeedIdState: MutableState<Long?>,
    editingNeedState: MutableState<NeedEntity?>,
    showNeedSheetState: MutableState<Boolean>,
    showStatsSheetState: MutableState<Boolean>,
    showManagePocketsSheetState: MutableState<Boolean>,
    showSettingsSheetState: MutableState<Boolean>,
    showMotionLabSheetState: MutableState<Boolean>,
    showExportDialogState: MutableState<Boolean>,
    showMoreMenuState: MutableState<Boolean>,
    showFilterSheetState: MutableState<Boolean>,
    pendingCsvImportState: MutableState<CsvBackupUtils.CsvImportResult?>,
    pendingDeleteTransactionState: MutableState<TransactionEntity?>,
    pendingDeleteNeedState: MutableState<NeedEntity?>,
    showResetMonthDialogState: MutableState<Boolean>,
    insufficientBalanceDialogDataState: MutableState<WalletzViewModel.UiEvent.ShowInsufficientBalance?>,
) {
    var editingTransactionId by editingTransactionIdState
    var editingTransaction by editingTransactionState
    var showTransactionSheet by showTransactionSheetState
    var txSheetSession by mutableIntStateOf(0)
        private set
    var txDefaultType by mutableStateOf(com.walletz.app.data.CategoryCatalog.TYPE_EXPENSE)

    var editingNeedId by editingNeedIdState
    var editingNeed by editingNeedState
    var showNeedSheet by showNeedSheetState
    var needSheetSession by mutableIntStateOf(0)
        private set

    var showStatsSheet by showStatsSheetState
    var showManagePocketsSheet by showManagePocketsSheetState
    var showSettingsSheet by showSettingsSheetState
    var showMotionLabSheet by showMotionLabSheetState
    var showExportDialog by showExportDialogState
    var showMoreMenu by showMoreMenuState
    var showFilterSheet by showFilterSheetState

    var pendingCsvImport by pendingCsvImportState
    var pendingDeleteTransaction by pendingDeleteTransactionState
    var pendingDeleteNeed by pendingDeleteNeedState
    var showResetMonthDialog by showResetMonthDialogState
    var insufficientBalanceDialogData by insufficientBalanceDialogDataState

    var receiptTx by mutableStateOf<TransactionEntity?>(null)
    var receiptAnchor by mutableStateOf<Rect?>(null)
    var showBalanceContextMenu by mutableStateOf(false)
    var showApplePayDone by mutableStateOf(false)
    var recentDeltaAmount by mutableStateOf<Long?>(null)
    var recentDeltaKey by mutableIntStateOf(0)
    var lastDeletedTx by mutableStateOf<Pair<TransactionEntity, Long>?>(null)
    var lastDeletedNeed by mutableStateOf<Pair<NeedEntity, Long>?>(null)
    var showShakeUndoDialog by mutableStateOf(false)

    fun updateEditingTransaction(tx: TransactionEntity?) {
        editingTransaction = tx
        editingTransactionId = tx?.id
    }

    fun updateEditingNeed(need: NeedEntity?) {
        editingNeed = need
        editingNeedId = need?.id
    }

    fun openTransactionSheet(
        tx: TransactionEntity? = null,
        defaultType: String = com.walletz.app.data.CategoryCatalog.TYPE_EXPENSE
    ) {
        updateEditingTransaction(tx)
        txDefaultType = defaultType
        txSheetSession++
        showTransactionSheet = true
    }

    fun openNeedSheet(need: NeedEntity? = null) {
        updateEditingNeed(need)
        needSheetSession++
        showNeedSheet = true
    }

    val isAnyOverlayOpen: Boolean
        get() = showTransactionSheet ||
            showNeedSheet ||
            showStatsSheet ||
            showManagePocketsSheet ||
            showSettingsSheet ||
            showMotionLabSheet ||
            receiptTx != null ||
            showBalanceContextMenu ||
            showShakeUndoDialog ||
            showExportDialog ||
            showMoreMenu ||
            showFilterSheet ||
            pendingCsvImport != null ||
            pendingDeleteTransaction != null ||
            pendingDeleteNeed != null ||
            showResetMonthDialog ||
            insufficientBalanceDialogData != null
}

@Composable
internal fun rememberWalletzOverlayState(): WalletzOverlayState {
    val editingTransactionIdState = rememberSaveable { mutableStateOf<Long?>(null) }
    val editingTransactionState = remember { mutableStateOf<TransactionEntity?>(null) }
    val showTransactionSheetState = rememberSaveable { mutableStateOf(false) }

    val editingNeedIdState = rememberSaveable { mutableStateOf<Long?>(null) }
    val editingNeedState = remember { mutableStateOf<NeedEntity?>(null) }
    val showNeedSheetState = rememberSaveable { mutableStateOf(false) }

    val showStatsSheetState = rememberSaveable { mutableStateOf(false) }
    val showManagePocketsSheetState = rememberSaveable { mutableStateOf(false) }
    val showSettingsSheetState = rememberSaveable { mutableStateOf(false) }
    val showMotionLabSheetState = rememberSaveable { mutableStateOf(false) }
    val showExportDialogState = rememberSaveable { mutableStateOf(false) }
    val showMoreMenuState = remember { mutableStateOf(false) }
    val showFilterSheetState = remember { mutableStateOf(false) }

    val pendingCsvImportState = remember { mutableStateOf<CsvBackupUtils.CsvImportResult?>(null) }
    val pendingDeleteTransactionState = remember { mutableStateOf<TransactionEntity?>(null) }
    val pendingDeleteNeedState = remember { mutableStateOf<NeedEntity?>(null) }
    val showResetMonthDialogState = remember { mutableStateOf(false) }
    val insufficientBalanceDialogDataState = remember {
        mutableStateOf<WalletzViewModel.UiEvent.ShowInsufficientBalance?>(null)
    }

    return remember {
        WalletzOverlayState(
            editingTransactionIdState = editingTransactionIdState,
            editingTransactionState = editingTransactionState,
            showTransactionSheetState = showTransactionSheetState,
            editingNeedIdState = editingNeedIdState,
            editingNeedState = editingNeedState,
            showNeedSheetState = showNeedSheetState,
            showStatsSheetState = showStatsSheetState,
            showManagePocketsSheetState = showManagePocketsSheetState,
            showSettingsSheetState = showSettingsSheetState,
            showMotionLabSheetState = showMotionLabSheetState,
            showExportDialogState = showExportDialogState,
            showMoreMenuState = showMoreMenuState,
            showFilterSheetState = showFilterSheetState,
            pendingCsvImportState = pendingCsvImportState,
            pendingDeleteTransactionState = pendingDeleteTransactionState,
            pendingDeleteNeedState = pendingDeleteNeedState,
            showResetMonthDialogState = showResetMonthDialogState,
            insufficientBalanceDialogDataState = insufficientBalanceDialogDataState,
        )
    }
}

@Composable
internal fun WalletzOverlaysHost(
    backdrop: GlassBackdrop,
    uiState: WalletzUiState,
    overlayState: WalletzOverlayState,
    viewModel: WalletzViewModel,
    isBalanceHidden: Boolean,
    onShowMessage: (String) -> Unit,
    onLaunchCsvExport: (String) -> Unit,
    onLaunchDocxExport: (String) -> Unit,
    onLaunchCsvImport: () -> Unit,
    onTogglePrivacy: () -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(overlayState.showTransactionSheet) {
        if (!overlayState.showTransactionSheet) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            if (overlayState.editingTransactionId != null || overlayState.editingTransaction != null) {
                delay(450)
                if (!overlayState.showTransactionSheet) overlayState.updateEditingTransaction(null)
            }
        }
    }
    LaunchedEffect(overlayState.showNeedSheet) {
        if (!overlayState.showNeedSheet) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            if (overlayState.editingNeedId != null || overlayState.editingNeed != null) {
                delay(450)
                if (!overlayState.showNeedSheet) overlayState.updateEditingNeed(null)
            }
        }
    }

    val txSheetVisible = overlayState.showTransactionSheet &&
        (overlayState.editingTransactionId == null || overlayState.editingTransaction != null)
    var keepTxSheetMounted by remember { mutableStateOf(false) }
    if (txSheetVisible) keepTxSheetMounted = true
    LaunchedEffect(txSheetVisible) {
        if (!txSheetVisible && keepTxSheetMounted) {
            delay(400)
            keepTxSheetMounted = false
        }
    }
    if (keepTxSheetMounted) {
        val txSavedMsg = stringResource(R.string.msg_tx_saved)
        val txSavedFiltersMsg = stringResource(R.string.msg_tx_saved_filters_adjusted)
        val deletableTx = overlayState.editingTransaction?.takeIf { it.id > 0L }
        key(overlayState.txSheetSession) {
            TransactionSheet(
                visible = txSheetVisible,
                existing = overlayState.editingTransaction,
                uiState = uiState,
                defaultType = overlayState.txDefaultType,
                onDelete = deletableTx?.let { tx ->
                    {
                        overlayState.pendingDeleteTransaction = tx
                        overlayState.showTransactionSheet = false
                        overlayState.updateEditingTransaction(null)
                    }
                },
                onDismiss = { overlayState.showTransactionSheet = false },
                onSaveTransaction = { id, groupId, title, amount, type, category, note, ts, needId, wallet ->
                    viewModel.saveTransaction(
                        existingId = id,
                        existingTransferGroupId = groupId,
                        title = title,
                        amount = amount,
                        type = type,
                        category = category,
                        note = note,
                        timestamp = ts,
                        needId = needId,
                        walletSource = wallet,
                        savedMsg = txSavedMsg,
                        filtersAdjustedMsg = txSavedFiltersMsg
                    )
                },
                onSaveTransfer = { groupId, singleId, title, amount, fromWallet, toWallet, note, ts ->
                    viewModel.saveTransfer(
                        existingGroupId = groupId,
                        existingSingleId = singleId,
                        title = title,
                        amount = amount,
                        fromWallet = fromWallet,
                        toWallet = toWallet,
                        note = note,
                        timestamp = ts,
                        savedMsg = txSavedMsg,
                        filtersAdjustedMsg = txSavedFiltersMsg
                    )
                },
            )
        }
    }

    val needSheetVisible = overlayState.showNeedSheet &&
        (overlayState.editingNeedId == null || overlayState.editingNeed != null)
    var keepNeedSheetMounted by remember { mutableStateOf(false) }
    if (needSheetVisible) keepNeedSheetMounted = true
    LaunchedEffect(needSheetVisible) {
        if (!needSheetVisible && keepNeedSheetMounted) {
            delay(400)
            keepNeedSheetMounted = false
        }
    }
    if (keepNeedSheetMounted) {
        key(overlayState.needSheetSession) {
            NeedSheet(
                visible = needSheetVisible,
                existing = overlayState.editingNeed,
                onDismiss = { overlayState.showNeedSheet = false },
                onSaveNeed = { existingNeedItem, name, cost, category ->
                    viewModel.saveNeed(existingNeedItem, name, cost, category)
                },
                recentTransactions = uiState.periodTransactions
            )
        }
    }

    CategoryStatsSheet(
        visible = overlayState.showStatsSheet,
        uiState = uiState,
        onStepMonth = viewModel::stepMonth,
            onDismiss = { overlayState.showStatsSheet = false }
    )

    TransactionReceiptSheet(
        visible = overlayState.receiptTx != null,
        transaction = overlayState.receiptTx,
        anchorBounds = overlayState.receiptAnchor,
        onDismiss = {
            overlayState.receiptTx = null
            overlayState.receiptAnchor = null
        },
        onEdit = { tx ->
            overlayState.receiptTx = null
            overlayState.openTransactionSheet(tx)
        },
        onRepeat = { tx ->
            overlayState.receiptTx = null
            overlayState.openTransactionSheet(
                tx.copy(id = 0L, transferGroupId = null, timestamp = DateSyncUtils.nowMillis())
            )
        },
        onCopyAmount = { tx ->
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("amount", CurrencyUtils.formatRupiah(tx.amount)))
            onShowMessage(context.getString(R.string.msg_amount_copied))
        },
        onDelete = { tx ->
            overlayState.receiptTx = null
            overlayState.pendingDeleteTransaction = tx
        }
    )

    BalanceContextMenuSheet(
        visible = overlayState.showBalanceContextMenu,
        isBalanceHidden = isBalanceHidden,
        onDismiss = { overlayState.showBalanceContextMenu = false },
        onCopyBalance = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("balance", CurrencyUtils.formatRupiah(uiState.balanceSummary.balance)))
            onShowMessage(context.getString(R.string.msg_amount_copied))
        },
        onTogglePrivacy = onTogglePrivacy,
        onQuickTransfer = {
            overlayState.openTransactionSheet(null, com.walletz.app.data.CategoryCatalog.TYPE_TRANSFER)
        },
        onQuickIncome = {
            overlayState.openTransactionSheet(null, com.walletz.app.data.CategoryCatalog.TYPE_INCOME)
        }
    )

    val recentDeletedTx = overlayState.lastDeletedTx
    val recentDeletedNeed = overlayState.lastDeletedNeed
    val undoIsNeed = when {
        recentDeletedNeed != null && recentDeletedTx != null -> recentDeletedNeed.second >= recentDeletedTx.second
        recentDeletedNeed != null -> true
        else -> false
    }
    if (overlayState.showShakeUndoDialog && (recentDeletedTx != null || recentDeletedNeed != null)) {
        GlassDialog(
            visible = true,
            onDismissRequest = { overlayState.showShakeUndoDialog = false },
            backdrop = backdrop
        ) {
            Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
                Text(
                    text = stringResource(R.string.dialog_shake_undo_title),
                    style = WalletzText.Title,
                    color = WalletzColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(HigSpace.Base))
                Text(
                    text = stringResource(R.string.dialog_shake_undo_msg),
                    style = WalletzText.BodyCompact,
                    color = WalletzColors.MonoTextSecondary
                )
            }
            IosAlertButtonPair(
                cancelText = stringResource(R.string.btn_cancel),
                onCancel = { overlayState.showShakeUndoDialog = false },
                confirmText = stringResource(R.string.btn_undo),
                onConfirm = {
                    if (undoIsNeed && recentDeletedNeed != null) {
                        viewModel.restoreNeed(recentDeletedNeed.first)
                        overlayState.lastDeletedNeed = null
                    } else if (recentDeletedTx != null) {
                        val toRestore = recentDeletedTx.first
                        viewModel.saveTransaction(
                            existingId = null,
                            existingTransferGroupId = null,
                            title = toRestore.title,
                            amount = toRestore.amount,
                            type = toRestore.type,
                            category = toRestore.category,
                            note = toRestore.note,
                            timestamp = toRestore.timestamp,
                            needId = toRestore.needId,
                            walletSource = toRestore.walletSource,
                            savedMsg = context.getString(R.string.msg_tx_saved),
                            filtersAdjustedMsg = context.getString(R.string.msg_tx_saved_filters_adjusted)
                        )
                        overlayState.lastDeletedTx = null
                    }
                    overlayState.showShakeUndoDialog = false
                },
                isDestructive = false
            )
        }
    }

    var showOnboarding by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLoading, uiState.periodTransactions.size) {
        if (!uiState.isLoading && uiState.periodTransactions.isEmpty() && !OnboardingStore.isCompleted(context)) {
            showOnboarding = true
        } else if (!uiState.isLoading && uiState.periodTransactions.isNotEmpty() && !OnboardingStore.isCompleted(context)) {
            OnboardingStore.markCompleted(context)
        }
    }
    WalletzOnboardingSheet(
        visible = showOnboarding,
        onSaveOpeningBalance = { amount ->
            viewModel.saveTransaction(
                existingId = null,
                existingTransferGroupId = null,
                title = context.getString(R.string.onboarding_opening_balance_title),
                amount = amount,
                type = com.walletz.app.data.CategoryCatalog.TYPE_INCOME,
                category = com.walletz.app.data.CategoryCatalog.CATEGORY_ADJUSTMENT,
                note = "",
                timestamp = DateSyncUtils.nowMillis(),
                needId = null,
                walletSource = com.walletz.app.data.CategoryCatalog.WALLET_TUNAI,
                savedMsg = context.getString(R.string.msg_tx_saved),
                filtersAdjustedMsg = context.getString(R.string.msg_tx_saved_filters_adjusted)
            )
        },
        onFinish = { showOnboarding = false }
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ApplePayDoneOverlay(
            visible = overlayState.showApplePayDone,
            label = stringResource(R.string.done_transfer_label),
            onFinished = { overlayState.showApplePayDone = false }
        )
    }

    SettingsSheet(
        visible = overlayState.showSettingsSheet,
        onDismiss = { overlayState.showSettingsSheet = false },
        onExportReport = { overlayState.showExportDialog = true },
        onImportCsv = onLaunchCsvImport,
        onOpenMotionLab = { overlayState.showMotionLabSheet = true }
    )

    MotionLabSheet(
        visible = overlayState.showMotionLabSheet,
        onDismiss = { overlayState.showMotionLabSheet = false }
    )

    run {
        GlassSheet(
            visible = overlayState.showFilterSheet,
            onDismissRequest = { overlayState.showFilterSheet = false },
            backdrop = backdrop,
            shrinkBackdrop = false
        ) {
            Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_filter_title),
                            style = WalletzText.Title,
                            color = WalletzColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        GlassIconButton(
                            backdrop = backdrop,
                            onClick = { overlayState.showFilterSheet = false },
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
                    val filterDismissScope = rememberCoroutineScope()
                    var filterDismissJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                    val dismissFilterAfterFeedback: () -> Unit = {
                        filterDismissJob?.cancel()
                        filterDismissJob = filterDismissScope.launch {
                            delay(220L)
                            overlayState.showFilterSheet = false
                        }
                    }
                    FilterChipsRow(
                        uiState = uiState,
                        onResetAll = {
                            viewModel.setPeriodAll()
                            viewModel.clearTypeAndCategoryFilters()
                            uiState.walletFilter?.let { viewModel.toggleWalletFilter(it) }
                            dismissFilterAfterFeedback()
                        },
                        onToggleType = {
                            viewModel.toggleTypeFilter(it)
                            dismissFilterAfterFeedback()
                        }
                    )
            }
        }
    }

    val hasActiveTxFilter = uiState.typeFilter != null ||
        uiState.categoryFilter != null ||
        uiState.walletFilter != null

    WalletzDropdownMenu(
        expanded = overlayState.showMoreMenu,
        onDismissRequest = { overlayState.showMoreMenu = false }
    ) {
        HeaderMenuItem(
            index = 0,
            label = stringResource(R.string.menu_filter),
            iconRes = R.drawable.ic_tune,
            showChevron = false,
            trailingBadge = if (hasActiveTxFilter) "•" else null,
            onClick = {
                overlayState.showMoreMenu = false
                overlayState.showFilterSheet = true
            }
        )
        HeaderMenuItem(
            index = 1,
            label = stringResource(R.string.menu_stats),
            iconRes = R.drawable.ic_chart,
            showChevron = false,
            onClick = {
                overlayState.showMoreMenu = false
                overlayState.showStatsSheet = true
            }
        )
        HeaderMenuItem(
            index = 2,
            label = stringResource(R.string.menu_manage_pockets),
            iconRes = R.drawable.ic_pockets,
            showChevron = false,
            onClick = {
                overlayState.showMoreMenu = false
                overlayState.showManagePocketsSheet = true
            }
        )
        HeaderMenuItem(
            index = 3,
            label = stringResource(R.string.menu_settings),
            iconRes = R.drawable.ic_backup,
            showChevron = false,
            onClick = {
                overlayState.showMoreMenu = false
                overlayState.showSettingsSheet = true
            }
        )
        HeaderMenuDivider()
        HeaderMenuItem(
            index = 4,
            label = stringResource(R.string.menu_reset_month),
            iconRes = R.drawable.ic_restart,
            isDestructive = true,
            onClick = {
                overlayState.showMoreMenu = false
                overlayState.showResetMonthDialog = true
            }
        )
    }

    LocalRowContextMenu.current?.let { menuState ->
        IosRowContextMenuOverlay(
            state = menuState,
            backdrop = backdrop
        )
    }

    run {
        val activeMonthLabel = DateSyncUtils.formatMonthLabel(uiState.activeMonthAnchorMillis)
        ExportReportDialog(
            visible = overlayState.showExportDialog,
            monthLabel = activeMonthLabel,
            activeMonthItemCount = uiState.activeMonthReportItemCount,
            onDismiss = { overlayState.showExportDialog = false },
            onExportCsv = {
                val stamp = System.currentTimeMillis() / 1000
                onLaunchCsvExport("Walletz_$stamp.csv")
            },
            onExportDocx = {
                if (uiState.activeMonthReportItemCount < DocxReportGenerator.MIN_REQUIRED_ITEMS) {
                    onShowMessage(context.getString(R.string.err_docx_min_items))
                } else {
                    val cleanMonth = activeMonthLabel.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_")
                    onLaunchDocxExport("Walletz_Report_$cleanMonth.docx")
                }
            }
        )
    }

    run {
        val addedMsg = stringResource(R.string.msg_pocket_added)
        val updatedMsg = stringResource(R.string.msg_pocket_updated)
        val deletedMsg = stringResource(R.string.msg_pocket_deleted)
        val duplicateMsg = stringResource(R.string.err_pocket_duplicate)
        val emptyMsg = stringResource(R.string.err_name_required)
        val lastGuardMsg = stringResource(R.string.err_pocket_last_guard)
        val lockedMsg = stringResource(R.string.msg_pocket_cash_locked)

        ManagePocketsSheet(
            visible = overlayState.showManagePocketsSheet,
            uiState = uiState,
            isBalanceHidden = isBalanceHidden,
            onDismiss = { overlayState.showManagePocketsSheet = false },
            onAddPocket = { name, iconKey, colorHex ->
                viewModel.addPocket(
                    rawName = name,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    successMsg = addedMsg,
                    duplicateMsg = duplicateMsg,
                    emptyMsg = emptyMsg
                )
            },
            onEditPocket = { id, newName, iconKey, colorHex ->
                viewModel.renamePocket(
                    pocketId = id,
                    rawNewName = newName,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    successMsg = updatedMsg,
                    duplicateMsg = duplicateMsg,
                    emptyMsg = emptyMsg,
                    lockedMsg = lockedMsg
                )
            },
            onMovePocket = { id, moveUp ->
                viewModel.movePocketOrder(id, moveUp)
            },
            onLockedPocketTap = { viewModel.showMessage(lockedMsg) },
            onDeletePocket = { id ->
                viewModel.deletePocket(
                    pocketId = id,
                    successMsg = deletedMsg,
                    lastPocketGuardMsg = lastGuardMsg,
                    lockedMsg = lockedMsg
                )
            }
        )
    }

    var lastCsvImport by remember { mutableStateOf<CsvBackupUtils.CsvImportResult?>(null) }
    if (overlayState.pendingCsvImport != null) lastCsvImport = overlayState.pendingCsvImport
    LaunchedEffect(overlayState.pendingCsvImport) {
        if (overlayState.pendingCsvImport == null && lastCsvImport != null) {
            delay(220)
            lastCsvImport = null
        }
    }
    lastCsvImport?.let { parsed ->
        val importedFmt = stringResource(R.string.msg_csv_imported_fmt)
        val importedSkippedFmt = stringResource(R.string.msg_csv_imported_skipped_fmt)
        val ioWriteError = stringResource(R.string.err_io_write)
        ConfirmCsvImportDialog(
            visible = overlayState.pendingCsvImport != null,
            parsed = parsed,
            onDismiss = { overlayState.pendingCsvImport = null },
            onConfirm = {
                viewModel.applyCsvImport(
                    parsed = parsed,
                    successTemplate = importedFmt,
                    skippedTemplate = importedSkippedFmt,
                    errorMsg = ioWriteError
                )
            }
        )
    }

    var lastDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }
    if (overlayState.pendingDeleteTransaction != null) lastDeleteTx = overlayState.pendingDeleteTransaction
    LaunchedEffect(overlayState.pendingDeleteTransaction) {
        if (overlayState.pendingDeleteTransaction == null && lastDeleteTx != null) {
            delay(280)
            lastDeleteTx = null
        }
    }
    lastDeleteTx?.let { txToDelete ->
        val txDeletedMsg = stringResource(R.string.msg_tx_deleted)
        ConfirmDeleteTransactionDialog(
            visible = overlayState.pendingDeleteTransaction != null,
            transaction = txToDelete,
            onDismiss = { overlayState.pendingDeleteTransaction = null },
            onConfirm = {
                overlayState.lastDeletedTx = txToDelete to System.currentTimeMillis()
                viewModel.deleteTransactionWithUndo(txToDelete, txDeletedMsg)
            }
        )
    }

    var lastDeleteNeed by remember { mutableStateOf<NeedEntity?>(null) }
    if (overlayState.pendingDeleteNeed != null) lastDeleteNeed = overlayState.pendingDeleteNeed
    LaunchedEffect(overlayState.pendingDeleteNeed) {
        if (overlayState.pendingDeleteNeed == null && lastDeleteNeed != null) {
            delay(280)
            lastDeleteNeed = null
        }
    }
    lastDeleteNeed?.let { needToDelete ->
        val needDeletedMsg = stringResource(R.string.msg_need_deleted)
        ConfirmDeleteNeedDialog(
            visible = overlayState.pendingDeleteNeed != null,
            need = needToDelete,
            onDismiss = { overlayState.pendingDeleteNeed = null },
            onConfirm = {
                viewModel.deleteNeedWithUndo(needToDelete, needDeletedMsg)
            }
        )
    }

    var lastInsufficient by remember { mutableStateOf<WalletzViewModel.UiEvent.ShowInsufficientBalance?>(null) }
    if (overlayState.insufficientBalanceDialogData != null) lastInsufficient = overlayState.insufficientBalanceDialogData
    LaunchedEffect(overlayState.insufficientBalanceDialogData) {
        if (overlayState.insufficientBalanceDialogData == null && lastInsufficient != null) {
            delay(220)
            lastInsufficient = null
        }
    }
    lastInsufficient?.let { info ->
        InsufficientBalanceDialog(
            visible = overlayState.insufficientBalanceDialogData != null,
            itemName = info.itemName,
            requiredAmount = info.requiredAmount,
            availableBalance = info.availableBalance,
            isNeed = info.isNeed,
            onDismiss = { overlayState.insufficientBalanceDialogData = null }
        )
    }

    run {
        val monthResetFmt = stringResource(R.string.msg_month_reset_fmt)
        val monthResetError = stringResource(R.string.err_io_write)
        ConfirmResetMonthDialog(
            visible = overlayState.showResetMonthDialog,
            transactionCount = uiState.currentMonthTransactionCount,
            onDismiss = { overlayState.showResetMonthDialog = false },
            onConfirm = {
                viewModel.resetCurrentMonthWithBackup(monthResetFmt, monthResetError)
            }
        )
    }


}
