package com.walletz.app.ui.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.walletz.app.ui.hig.HigMotion
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.ExperimentalFoundationApi

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.PeriodMode
import com.walletz.app.ui.WalletzUiState
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.GlassBackdrop
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.GlassSegmentedControl
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigSearchField
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.TxDayGroup
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import kotlin.math.abs
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import com.walletz.app.ui.hig.HigType
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.walletz.app.ui.hig.HigChevron

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TransactionsPagerPage(
    txPane: ListPane,
    txListState: LazyListState,
    backdrop: GlassBackdrop,
    txDayGroups: List<TxDayGroup>,
    periodMode: PeriodMode,
    activeMonthAnchorMillis: Long,
    onTogglePeriod: () -> Unit,
    canStepMonthForward: Boolean = false,
    canStepMonthBackward: Boolean = false,
    onStepMonth: (Int) -> Unit = {},
    restoreCount: Int,
    walletFilterActive: Boolean,
    newTxIds: Set<Long>,
    currentDayStart: Long,
    yesterdayDayStart: Long,
    isTxListEntered: Boolean,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp,
    onAddTransaction: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDuplicateTransaction: (TransactionEntity) -> Unit,
    onCopyTransactionAmount: (TransactionEntity) -> Unit,
    onRequestDeleteTransaction: (TransactionEntity) -> Unit,
    onOpenReceipt: ((TransactionEntity, Rect?) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    val searchPlaceholder = stringResource(R.string.search_transactions_placeholder)
    val clearLabel = stringResource(R.string.btn_clear)
    val thisWeekLabel = stringResource(R.string.tx_group_this_week)
    val lastMonthLabel = stringResource(R.string.tx_group_last_month)

    Crossfade(
        targetState = txPane,
        animationSpec = WalletzMotion.enter(235),
        label = "tx_empty_swap"
    ) { pane ->
        if (pane == ListPane.Loading) {
            WalletzListSkeleton()
        } else {
            val weekCutoff = remember(currentDayStart) { currentDayStart - 6L * 86_400_000L }
            val periodGroups = remember(txDayGroups, searchQuery, weekCutoff, thisWeekLabel, lastMonthLabel) {
                val flat = txDayGroups.flatMap { it.items }
                val q = searchQuery.trim()
                val filtered = if (q.isEmpty()) {
                    flat
                } else {
                    val ql = q.lowercase()
                    flat.filter { item ->
                        val typeMatches = when (ql) {
                            "pengeluaran", "expense" -> item.type == CategoryCatalog.TYPE_EXPENSE
                            "pemasukan", "income" -> item.type == CategoryCatalog.TYPE_INCOME
                            "transfer" -> item.type == CategoryCatalog.TYPE_TRANSFER
                            else -> false
                        }
                        typeMatches ||
                            item.title.contains(q, ignoreCase = true) ||
                            item.category.contains(q, ignoreCase = true) ||
                            item.walletSource.contains(q, ignoreCase = true) ||
                            item.note.contains(q, ignoreCase = true)
                    }
                }
                val (thisWeek, earlier) = filtered.partition { it.timestamp >= weekCutoff }
                buildList {
                    if (thisWeek.isNotEmpty()) add(thisWeekLabel to thisWeek)
                    if (earlier.isNotEmpty()) add(lastMonthLabel to earlier)
                }
            }
            val swipeCoordinator = remember { SwipeRevealCoordinator() }
            LaunchedEffect(txListState.isScrollInProgress) {
                if (txListState.isScrollInProgress) {
                    swipeCoordinator.activeKey = null
                }
            }
            CompositionLocalProvider(LocalSwipeRevealCoordinator provides swipeCoordinator) {
                LazyColumn(
                    flingBehavior = rememberIosFlingBehavior(),
                    state = txListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .iosDragToDismissKeyboard()
                        .iosTopScrollEdgeFade(txListState)
                        .momentumGearShiftHaptics(txListState)
                        .iosScrollIndicator(txListState),
                    contentPadding = PaddingValues(top = topContentPadding + HigSpace.Micro, bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.Top
                ) {
                    item(key = "tx_search_field", contentType = "tx_search") {
                        val periodLabel = when (periodMode) {
                            PeriodMode.ALL -> stringResource(R.string.chip_all)
                            PeriodMode.CURRENT_MONTH -> DateSyncUtils.formatMonthLabel(activeMonthAnchorMillis)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = HigSpace.Tight, bottom = HigSpace.Tight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                        ) {
                            val txKb = LocalSoftwareKeyboardController.current
                            val txFocus = LocalFocusManager.current
                            HigSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = searchPlaceholder,
                                clearLabel = clearLabel,
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedVisibility(
                                visible = searchQuery.isNotEmpty(),
                                enter = fadeIn(WalletzMotion.enter(170)) + expandHorizontally(WalletzMotion.size()),
                                exit = fadeOut(WalletzMotion.exit(130)) + shrinkHorizontally(WalletzMotion.size())
                            ) {
                                Text(
                                    text = stringResource(R.string.btn_cancel),
                                    style = WalletzText.BodyStrong,
                                    color = WalletzColors.Info,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .hapticClickable(haptic = HapticKind.Tick) {
                                            searchQuery = ""
                                            txKb?.hide()
                                            txFocus.clearFocus()
                                        }
                                        .padding(horizontal = HigSpace.Micro, vertical = HigSpace.Tight)
                                )
                            }
                            val (periodInteraction, periodScale) = rememberPressScale(scaleDown = 0.92f)
                            val (prevInteraction, prevScale) = rememberPressScale(scaleDown = 0.86f, enabled = canStepMonthBackward)
                            val (nextInteraction, nextScale) = rememberPressScale(scaleDown = 0.86f, enabled = canStepMonthForward)
                            Row(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .background(WalletzColors.FillSubtle)
                                    .padding(horizontal = if (periodMode == PeriodMode.CURRENT_MONTH) 4.dp else HigSpace.Base),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (periodMode == PeriodMode.CURRENT_MONTH) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .graphicsLayer {
                                                scaleX = prevScale.value
                                                scaleY = prevScale.value
                                            }
                                            .clip(CircleShape)
                                            .hapticClickable(
                                                interactionSource = prevInteraction,
                                                indication = null,
                                                enabled = canStepMonthBackward,
                                                haptic = HapticKind.Selection
                                            ) { onStepMonth(-1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        HigChevron(
                                            pointsEnd = false,
                                            color = if (canStepMonthBackward) WalletzColors.TextPrimary else WalletzColors.TextDisabled
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = periodScale.value
                                            scaleY = periodScale.value
                                        }
                                        .clip(CircleShape)
                                        .hapticClickable(
                                            interactionSource = periodInteraction,
                                            indication = null,
                                            haptic = HapticKind.Tick,
                                            onClick = onTogglePeriod
                                        )
                                        .padding(horizontal = if (periodMode == PeriodMode.CURRENT_MONTH) 4.dp else 2.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = periodLabel,
                                        style = WalletzText.NumericCaption.copy(fontWeight = FontWeight.SemiBold),
                                        color = WalletzColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (periodMode == PeriodMode.ALL) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_chevron_down),
                                            contentDescription = stringResource(R.string.cd_period_scope),
                                            tint = WalletzColors.TextSecondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                if (periodMode == PeriodMode.CURRENT_MONTH) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .graphicsLayer {
                                                scaleX = nextScale.value
                                                scaleY = nextScale.value
                                            }
                                            .clip(CircleShape)
                                            .hapticClickable(
                                                interactionSource = nextInteraction,
                                                indication = null,
                                                enabled = canStepMonthForward,
                                                haptic = HapticKind.Selection
                                            ) { onStepMonth(1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        HigChevron(
                                            pointsEnd = true,
                                            color = if (canStepMonthForward) WalletzColors.TextPrimary else WalletzColors.TextDisabled
                                        )
                                    }
                                }
                            }
                        }
                    }
                        if (pane == ListPane.Empty) {
                            item(key = "tx_empty_period", contentType = "tx_empty") {
                                EmptyStatePanel(
                                    iconRes = R.drawable.ic_wallet_cash,
                                    title = stringResource(R.string.empty_transactions_title),
                                    message = stringResource(R.string.empty_transactions),
                                    actionLabel = stringResource(R.string.btn_add_transaction),
                                    onAction = onAddTransaction
                                )
                            }
                        }
                        periodGroups.forEachIndexed { groupIdx, (headerLabel, itemsInGroup) ->
                            item(key = "tx_period_header_$groupIdx", contentType = "tx_period_header") {
                                DateGroupHeader(
                                    label = headerLabel,
                                    modifier = Modifier.padding(
                                        top = if (groupIdx == 0) HigSpace.Micro else HigSpace.Base,
                                        bottom = HigSpace.Tight
                                    )
                                )
                            }
                            val lastIdx = itemsInGroup.lastIndex
                            itemsIndexed(
                                items = itemsInGroup,
                                key = { _, tx -> "tx_${tx.id}" },
                                contentType = { _, _ -> "tx_item" }
                            ) { idx, tx ->
                                val rowSlot = (5 + idx).coerceAtMost(11)
                                val rowShape = when {
                                    lastIdx == 0 -> HigShapes.Card
                                    idx == 0 -> TopRowShape
                                    idx == lastIdx -> BottomRowShape
                                    else -> RectangleShape
                                }
                                HigContentCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(placementSpec = if (WalletzMotion.isReduced) snap() else HigMotion.smooth())
                                        .staggeredEntrance(
                                            visible = isTxListEntered,
                                            index = rowSlot,
                                            durationMs = 340,
                                            offsetYDp = 16.dp,
                                            offsetXDp = (-14).dp,
                                            initialScale = 0.982f
                                        ),
                                    shape = rowShape,
                                    showBorder = false,
                                    contentPadding = ZeroContentPadding
                                ) {
                                    if (idx > 0) {
                                        WalletzHairlineDivider(
                                            modifier = Modifier.padding(
                                                start = HigSize.RowTextStartWithIcon,
                                                end = HigSpace.Base
                                            )
                                        )
                                    }
                                    var itemBounds by remember { mutableStateOf<Rect?>(null) }
                                    SwipeToDeleteContainer(
                                        modifier = Modifier
                                            .onGloballyPositioned { coords ->
                                                if (coords.isAttached) itemBounds = coords.boundsInRoot()
                                            }
                                            .appleWalletEntryPop(active = tx.id in newTxIds)
                                            .walletzNewFlash(
                                                active = tx.id in newTxIds,
                                                shape = rowShape
                                            ),
                                        resetKey = restoreCount,
                                        confirmBeforeDismiss = true,
                                        onEdit = { onEditTransaction(tx) },
                                        onDelete = { onRequestDeleteTransaction(tx) }
                                    ) {
                                        TransactionItemCard(
                                            tx = tx,
                                            walletFilterActive = walletFilterActive,
                                            onClick = {
                                                if (onOpenReceipt != null) {
                                                    onOpenReceipt(tx, itemBounds)
                                                } else {
                                                    onEditTransaction(tx)
                                                }
                                            },
                                            onDuplicate = { onDuplicateTransaction(tx) },
                                            onCopyAmount = { onCopyTransactionAmount(tx) },
                                            onDelete = { onRequestDeleteTransaction(tx) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Stable
internal class SwipeRevealCoordinator {
    var activeKey by mutableStateOf<Any?>(null)
}

internal val LocalSwipeRevealCoordinator = staticCompositionLocalOf<SwipeRevealCoordinator?> { null }

@Composable
internal fun FilterChipsRow(
    uiState: WalletzUiState,
    onResetAll: () -> Unit,
    onToggleType: (String) -> Unit
) {
    val allChecked = uiState.periodMode == PeriodMode.ALL &&
        uiState.typeFilter == null &&
        uiState.categoryFilter == null &&
        uiState.walletFilter == null

    val selectedIndex = when {
        allChecked -> 0
        uiState.typeFilter == CategoryCatalog.TYPE_INCOME -> 1
        uiState.typeFilter == CategoryCatalog.TYPE_EXPENSE -> 2
        else -> -1
    }

    val options = listOf(
        stringResource(R.string.chip_all),
        stringResource(R.string.chip_income),
        stringResource(R.string.chip_expense)
    )

    GlassSegmentedControl(
        options = options,
        selectedIndex = selectedIndex,
        onSelect = { index ->
            when (index) {
                0 -> onResetAll()
                1 -> onToggleType(CategoryCatalog.TYPE_INCOME)
                2 -> onToggleType(CategoryCatalog.TYPE_EXPENSE)
            }
        },
        backdrop = currentWalletzBackdrop(),
        allowReselect = true
    )
}

/**
 * Swipe-untuk-hapus ala iOS: geser ke kiri menahan tombol Hapus di sisi kanan baris, geser penuh langsung
 * memicu [onDelete] (haptic saat melewati ambang). Ketuk baris saat terbuka untuk menutupnya.
 * Geser ke kanan saat baris tertutup tidak ditangkap, jadi pager tetap bisa pindah tab dari baris.
 * [confirmBeforeDismiss] true: [onDelete] membuka dialog konfirmasi dan baris kembali menutup.
 */
@Composable
internal fun SwipeToDeleteContainer(
    modifier: Modifier = Modifier,
    resetKey: Any = Unit,
    confirmBeforeDismiss: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptics = rememberWalletzHaptics()
    val currentOnEdit by rememberUpdatedState(onEdit)
    // onDelete menangkap objek item. Tanpa rememberUpdatedState, dialog hapus dan Undo bisa memakai data lama
    // setelah item diedit.
    val currentOnDelete by rememberUpdatedState(onDelete)
    val currentConfirmBeforeDismiss by rememberUpdatedState(confirmBeforeDismiss)
    androidx.compose.runtime.key(resetKey) {
        val scope = rememberCoroutineScope()
        val offsetX = remember { Animatable(0f) }
        var widthPx by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val actionCount = if (onEdit != null) 2 else 1
        val unitPx = with(LocalDensity.current) { 88.dp.toPx() }
        val actionPx = unitPx * actionCount
        // Tinggi baris menciut setelah dihapus (jalur tanpa dialog konfirmasi).
        val collapse = remember { Animatable(1f) }
        val commitPx = (widthPx * 0.55f).coerceAtLeast(actionPx * 1.6f)
        val isRevealed by remember(actionPx) { derivedStateOf { offsetX.value < -actionPx * 0.5f } }
        val revealSpring: FiniteAnimationSpec<Float> = remember(WalletzMotion.isReduced) {
            if (WalletzMotion.isReduced) snap() else spring(dampingRatio = 0.84f, stiffness = 500f)
        }
        val coordinator = LocalSwipeRevealCoordinator.current
        val revealToken = remember { Any() }

        LaunchedEffect(coordinator?.activeKey) {
            if (coordinator != null && coordinator.activeKey != revealToken && offsetX.value != 0f && !dragging) {
                offsetX.animateTo(0f, revealSpring)
            }
        }
        DisposableEffect(coordinator) {
            onDispose {
                if (coordinator?.activeKey == revealToken) {
                    coordinator.activeKey = null
                }
            }
        }

        suspend fun commit() {
            haptics.heavy()
            if (coordinator?.activeKey == revealToken) {
                coordinator.activeKey = null
            }
            if (currentConfirmBeforeDismiss) {
                currentOnDelete()
                offsetX.animateTo(0f, revealSpring)
            } else {
                offsetX.animateTo(-widthPx, revealSpring)
                currentOnDelete()
                collapse.animateTo(0f, if (WalletzMotion.isReduced) snap() else HigMotion.smooth())
                delay(350L)
                offsetX.snapTo(0f)
                collapse.snapTo(1f)
            }
        }

        fun settle(velocity: Float) {
            val x = offsetX.value
            scope.launch {
                when {
                    x <= -commitPx || (velocity < -1800f && x < -actionPx * 0.5f) -> commit()
                    velocity > 400f -> {
                        if (coordinator?.activeKey == revealToken) coordinator.activeKey = null
                        offsetX.animateTo(0f, revealSpring, initialVelocity = velocity)
                    }
                    x < -actionPx * 0.32f || velocity < -350f -> {
                        coordinator?.activeKey = revealToken
                        offsetX.animateTo(-actionPx, revealSpring, initialVelocity = velocity)
                    }
                    else -> {
                        if (coordinator?.activeKey == revealToken) coordinator.activeKey = null
                        offsetX.animateTo(0f, revealSpring, initialVelocity = velocity)
                    }
                }
            }
        }

        // Haptic sekali saat jari melewati ambang geser penuh (bukan saat animasi commit).
        LaunchedEffect(commitPx) {
            var crossed = false
            snapshotFlow { dragging && offsetX.value <= -commitPx }.collect { now ->
                if (now && !crossed) haptics.tick()
                crossed = now
            }
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .onSizeChanged { widthPx = it.width.toFloat() }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val h = (placeable.height * collapse.value).roundToInt()
                    layout(placeable.width, h) { placeable.place(0, 0) }
                }
                .clipToBounds()
        ) {
            // Tombol aksi di belakang baris. Lebarnya mengikuti geseran supaya hanya muncul di area yang terbuka.
            // Dengan dua aksi, Hapus ada di tepi luar dan melebar mengisi ruang saat ditarik melewati lebar aksi.
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .layout { measurable, constraints ->
                            val w = (-offsetX.value).roundToInt().coerceIn(0, constraints.maxWidth)
                            val placeable = measurable.measure(Constraints.fixed(w, constraints.maxHeight))
                            layout(w, placeable.height) { placeable.place(0, 0) }
                        }
                        .clipToBounds()
                ) {
                    val editWidth: () -> Int = {
                        if (actionCount < 2) 0 else {
                            val reveal = -offsetX.value
                            if (reveal <= actionPx) (reveal * (actionCount - 1) / actionCount).roundToInt()
                            else (unitPx * (actionCount - 1)).roundToInt()
                        }
                    }
                    if (actionCount > 1) {
                        SwipeActionButton(
                            width = editWidth,
                            progress = { ((-offsetX.value) / actionPx).coerceIn(0f, 1f) },
                            color = WalletzColors.Info,
                            iconRes = R.drawable.ic_edit,
                            label = stringResource(R.string.action_edit),
                            enabled = isRevealed,
                            onClick = {
                                if (coordinator?.activeKey == revealToken) coordinator.activeKey = null
                                scope.launch { offsetX.animateTo(0f, revealSpring) }
                                haptics.tick()
                                currentOnEdit?.invoke()
                            }
                        )
                    }
                    SwipeActionButton(
                        width = { ((-offsetX.value) - editWidth()).roundToInt().coerceAtLeast(0) },
                        progress = { ((-offsetX.value) / actionPx).coerceIn(0f, 1f) },
                        isFullSwipe = dragging && offsetX.value <= -commitPx,
                        color = WalletzColors.Danger,
                        iconRes = R.drawable.ic_delete,
                        label = stringResource(R.string.btn_delete_confirm),
                        enabled = isRevealed,
                        onClick = { scope.launch { commit() } }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            val slopPx = viewConfiguration.touchSlop * 0.55f
                            var totalDx = 0f
                            var totalDy = 0f
                            var lockedHorizontal = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) break
                                val delta = change.positionChange()
                                if (!lockedHorizontal) {
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    if (abs(totalDy) > slopPx && abs(totalDy) > abs(totalDx)) {
                                        break
                                    }
                                    if (abs(totalDx) > slopPx && abs(totalDx) >= abs(totalDy) * 0.85f) {
                                        val x = offsetX.value
                                        if (totalDx < 0f || x < 0f) {
                                            lockedHorizontal = true
                                            dragging = true
                                            coordinator?.activeKey = revealToken
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                offsetX.snapTo(
                                                    (x + swipeDamped(x, totalDx, commitPx, widthPx)).coerceIn(-widthPx, 0f)
                                                )
                                            }
                                        } else {
                                            break
                                        }
                                    }
                                } else {
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val x = offsetX.value
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        offsetX.snapTo(
                                            (x + swipeDamped(x, delta.x, commitPx, widthPx)).coerceIn(-widthPx, 0f)
                                        )
                                    }
                                }
                            }
                            if (lockedHorizontal) {
                                dragging = false
                                settle(tracker.calculateVelocity().x)
                            }
                        }
                    }
            ) {
                content()
                // Saat terbuka, ketuk di mana pun pada baris untuk menutupnya (bukan membuka edit).
                if (isRevealed) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (coordinator?.activeKey == revealToken) coordinator.activeKey = null
                                scope.launch { offsetX.animateTo(0f, revealSpring) }
                            }
                    )
                }
            }
        }
    }
}

/**
 * Resistensi swipe di atas ambang commit, seperti rubber band iOS: tiap piksel tambahan makin berat.
 * Gerak kembali (ke kanan) dan gerak di bawah ambang tetap 1:1.
 */
internal fun swipeDamped(x: Float, dx: Float, commitPx: Float, widthPx: Float): Float {
    if (dx >= 0f || x >= -commitPx) return dx
    val over = (-x - commitPx).coerceAtLeast(0f)
    val room = (widthPx - commitPx).coerceAtLeast(1f)
    return dx / (1f + over / (room * 0.35f))
}

@Composable
private fun SwipeActionButton(
    width: () -> Int,
    progress: () -> Float,
    color: Color,
    iconRes: Int,
    label: String,
    enabled: Boolean,
    isFullSwipe: Boolean = false,
    onClick: () -> Unit
) {
    val jumpScale by animateFloatAsState(
        targetValue = if (isFullSwipe) 1.20f else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.bouncyPress(),
        label = "swipe_full_jump_scale"
    )
    val jumpAlignBias by animateFloatAsState(
        targetValue = if (isFullSwipe) -1f else 0f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.snappy(),
        label = "swipe_full_jump_align"
    )
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .layout { measurable, constraints ->
                val w = width().coerceIn(0, constraints.maxWidth)
                val placeable = measurable.measure(Constraints.fixed(w, constraints.maxHeight))
                layout(w, placeable.height) { placeable.place(0, 0) }
            }
            .background(color)
            .clipToBounds()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = androidx.compose.ui.BiasAlignment(jumpAlignBias, 0f)
    ) {
        Column(
            modifier = Modifier
                .requiredWidth(88.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    val p = progress()
                    val sc = (0.65f + 0.35f * p) * jumpScale
                    scaleX = sc
                    scaleY = sc
                    alpha = (p * 1.8f).coerceIn(0f, 1f)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val contentTint = if (color.luminance() > 0.55f) WalletzColors.MonoBlack else WalletzColors.MonoWhite
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = HigType.Footnote,
                color = contentTint,
                maxLines = 1
            )
        }
    }
}

private class TxRowDisplay(
    val isTransfer: Boolean,
    val isPositiveFlow: Boolean,
    val isAdjustment: Boolean,
    val displayTitle: String,
    val displayCat: String,
    val omitCategory: Boolean,
    val trimmedNote: String,
    val showCustomNote: Boolean,
    val timeText: String,
    val timeAndWalletText: String,
    val amountText: String,
    val signedAmountText: String
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransactionItemCard(
    tx: TransactionEntity,
    walletFilterActive: Boolean = false,
    onClick: () -> Unit,
    onDuplicate: () -> Unit = {},
    onCopyAmount: () -> Unit = {},
    onDelete: () -> Unit
) {
    val haptics = rememberWalletzHaptics()
    val rowContextMenu = LocalRowContextMenu.current
    var rowBounds by remember { mutableStateOf<Rect?>(null) }
    val (interactionSource, scale) = rememberPressScale(scaleDown = 0.98f)
    val rowDisplay = remember(tx, DateSyncUtils.activeIsIndonesian, walletFilterActive) {
        val isTransfer = tx.type == CategoryCatalog.TYPE_TRANSFER
        val isPositiveFlow = tx.type == CategoryCatalog.TYPE_INCOME || (isTransfer && !tx.isTransferOut)
        val isAdjustment = tx.category == CategoryCatalog.CATEGORY_ADJUSTMENT
        val normalizedWallet = CategoryCatalog.normalizeWalletSource(tx.walletSource)
        val displayTitle = if (isAdjustment) {
            val suffix = " ($normalizedWallet)"
            val baseTitle = if (tx.title.endsWith(suffix, ignoreCase = true) && tx.title.length > suffix.length) {
                tx.title.dropLast(suffix.length)
            } else {
                tx.title
            }
            CategoryCatalog.displayAdjustmentTitle(baseTitle, DateSyncUtils.activeIsIndonesian)
        } else {
            tx.title
        }
        val displayWallet = CategoryCatalog.displayPocketName(normalizedWallet, DateSyncUtils.activeIsIndonesian)
        val walletBadgeText = if (isTransfer && !tx.transferPeerWallet.isNullOrBlank()) {
            val peer = CategoryCatalog.displayPocketName(tx.transferPeerWallet, DateSyncUtils.activeIsIndonesian)
            if (tx.isTransferOut) "$displayWallet → $peer" else "$peer → $displayWallet"
        } else {
            displayWallet
        }
        val trimmedNote = tx.note.trim()
        val showCustomNote = trimmedNote.isNotEmpty() && !CategoryCatalog.isBoilerplateNote(trimmedNote)
        val timeText = DateSyncUtils.formatRelativeOrShortDate(tx.timestamp, DateSyncUtils.activeIsIndonesian)
        val displayCat = CategoryCatalog.displayCategory(tx.category, DateSyncUtils.activeIsIndonesian)
        val omitCategory = displayTitle.trim().equals(displayCat.trim(), ignoreCase = true)
        val timeAndWalletText = if (walletFilterActive) timeText else "$timeText • $walletBadgeText"
        TxRowDisplay(
            isTransfer = isTransfer,
            isPositiveFlow = isPositiveFlow,
            isAdjustment = isAdjustment,
            displayTitle = displayTitle,
            displayCat = displayCat,
            omitCategory = omitCategory,
            trimmedNote = trimmedNote,
            showCustomNote = showCustomNote,
            timeText = timeText,
            timeAndWalletText = timeAndWalletText,
            amountText = CurrencyUtils.formatRupiah(tx.amount),
            signedAmountText = CurrencyUtils.formatSignedRupiah(tx.amount, isPositiveFlow)
        )
    }
    val isTransfer = rowDisplay.isTransfer
    val isPositiveFlow = rowDisplay.isPositiveFlow
    val isAdjustment = rowDisplay.isAdjustment
    val displayTitle = rowDisplay.displayTitle
    val trimmedNote = rowDisplay.trimmedNote
    val showCustomNote = rowDisplay.showCustomNote

    // Satu kalimat untuk TalkBack: jenis disebut lewat kata, tidak bergantung warna nominal.
    val typeLabel = stringResource(
        when {
            isTransfer -> R.string.cd_tx_transfer
            isPositiveFlow -> R.string.chip_income
            else -> R.string.chip_expense
        }
    )
    val summary = stringResource(
        R.string.cd_tx_summary_fmt,
        displayTitle, typeLabel, rowDisplay.amountText, rowDisplay.timeText
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) rowBounds = coords.boundsInRoot()
            }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .semantics(mergeDescendants = true) { contentDescription = summary }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = stringResource(R.string.cd_tx_edit_action),
                role = Role.Button,
                onClick = {
                    haptics.click()
                    onClick()
                },
                onLongClick = {
                    haptics.heavy()
                    rowContextMenu?.show(
                        bounds = rowBounds,
                        preview = {
                            TransactionItemPreview(
                                tx = tx,
                                rowDisplay = rowDisplay
                            )
                        },
                        onEdit = onClick,
                        onDuplicate = onDuplicate,
                        onCopyAmount = onCopyAmount,
                        onDelete = onDelete
                    )
                }
            )
            .padding(HigSpace.Base),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isNeutralCat = isTransfer || WalletzColors.isNeutralCategory(tx.category)
        val catColor = WalletzColors.categoryColor(tx.category)
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (isNeutralCat) WalletzColors.FillSubtle else catColor.copy(alpha = 0.16f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = categoryIconRes(tx.category, isTransfer)),
                contentDescription = null,
                tint = if (isNeutralCat) WalletzColors.TextSecondary else catColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(HigSpace.Base))

        val displayCat = rowDisplay.displayCat
        val omitCategory = rowDisplay.omitCategory
        val timeAndWalletText = rowDisplay.timeAndWalletText

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                style = WalletzText.ItemTitle,
                color = WalletzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!omitCategory) {
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                Text(
                    text = displayCat,
                    style = WalletzText.Caption,
                    color = WalletzColors.MonoTextSecondary,
                    maxLines = if (LocalDensity.current.fontScale > 1.15f) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showCustomNote) {
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                Text(
                    text = trimmedNote,
                    style = WalletzText.Caption,
                    color = WalletzColors.MonoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(HigSpace.Tight))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = rowDisplay.signedAmountText,
                style = WalletzText.Amount,
                maxLines = 1,
                softWrap = false,
                color = when {
                    isTransfer || isAdjustment -> WalletzColors.MonoTextSecondary
                    isPositiveFlow -> WalletzColors.Income
                    else -> WalletzColors.TextPrimary
                }
            )
            Spacer(modifier = Modifier.height(HigSpace.Micro))
            Text(
                text = timeAndWalletText,
                style = WalletzText.Caption,
                color = WalletzColors.MonoTextSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

internal enum class ListPane { Loading, Empty, Content }

internal fun listPaneOf(isLoading: Boolean, isEmpty: Boolean): ListPane = when {
    isLoading -> ListPane.Loading
    isEmpty -> ListPane.Empty
    else -> ListPane.Content
}

@Composable
internal fun DateGroupHeader(
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = HigSpace.Base,
                bottom = HigSpace.Micro
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = WalletzText.GroupHeader,
            color = WalletzColors.MonoTextSecondary,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
    }
}



@Composable
private fun TransactionItemPreview(
    tx: TransactionEntity,
    rowDisplay: TxRowDisplay
) {
    val isTransfer = rowDisplay.isTransfer
    val isPositiveFlow = rowDisplay.isPositiveFlow
    val isAdjustment = rowDisplay.isAdjustment
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(HigSpace.Base),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isNeutralCat = isTransfer || WalletzColors.isNeutralCategory(tx.category)
        val catColor = WalletzColors.categoryColor(tx.category)
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isNeutralCat) WalletzColors.FillSubtle else catColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = categoryIconRes(tx.category, isTransfer)),
                contentDescription = null,
                tint = if (isNeutralCat) WalletzColors.TextSecondary else catColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(HigSpace.Base))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rowDisplay.displayTitle,
                style = WalletzText.ItemTitle,
                color = WalletzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!rowDisplay.omitCategory) {
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                Text(
                    text = rowDisplay.displayCat,
                    style = WalletzText.Caption,
                    color = WalletzColors.MonoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(HigSpace.Tight))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = rowDisplay.signedAmountText,
                style = WalletzText.Amount,
                maxLines = 1,
                softWrap = false,
                color = when {
                    isTransfer || isAdjustment -> WalletzColors.MonoTextSecondary
                    isPositiveFlow -> WalletzColors.Income
                    else -> WalletzColors.TextPrimary
                }
            )
            Spacer(modifier = Modifier.height(HigSpace.Micro))
            Text(
                text = rowDisplay.timeAndWalletText,
                style = WalletzText.Caption,
                color = WalletzColors.MonoTextSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
