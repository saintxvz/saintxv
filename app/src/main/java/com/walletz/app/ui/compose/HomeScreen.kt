package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.theme.BalanceAmountLadderSingle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.ui.WalletzUiState
import com.walletz.app.ui.theme.BalanceAmountLadder
import androidx.compose.runtime.CompositionLocalProvider
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigChevron
import com.walletz.app.ui.hig.HigType
import com.walletz.app.ui.hig.tabular
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.ui.compose.HapticKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.PathEffect
import com.walletz.app.ui.hig.LocalGlassLightShiftState
import com.walletz.app.ui.hig.MotionLabStore
import com.walletz.app.notification.PendingDraft

@Composable
internal fun OverviewPagerPage(
    uiState: WalletzUiState,
    overviewListState: LazyListState,
    isBalanceHidden: Boolean,
    isHomeEntered: Boolean,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp,
    onTogglePrivacy: () -> Unit,
    onToggleWallet: (String) -> Unit,
    onOpenManagePockets: () -> Unit,
    onOpenStats: () -> Unit,
    onSeeAllTransactions: () -> Unit = {},
    pendingDrafts: List<PendingDraft> = emptyList(),
    onSaveDraft: (PendingDraft) -> Unit = {},
    onEditDraft: (PendingDraft) -> Unit = {},
    onDismissDraft: (PendingDraft) -> Unit = {},
    onLongPressBalance: () -> Unit = {},
    recentDeltaAmount: Long? = null,
    recentDeltaKey: Int = 0,
    zeroSpendDays: Int = 0
) {
    val flowDays = remember(uiState.sevenDayFlow, uiState.periodTransactions, DateSyncUtils.activeIsIndonesian) {
        val flow = uiState.sevenDayFlow
        val dayMs = 86_400_000L
        val dailySpend = LongArray(flow.size)
        for (tx in uiState.periodTransactions) {
            if (tx.type != CategoryCatalog.TYPE_EXPENSE) continue
            for (i in flow.indices) {
                val start = flow[i].dayStart
                val end = if (i + 1 < flow.size) flow[i + 1].dayStart else start + dayMs
                if (tx.timestamp in start until end) {
                    dailySpend[i] += tx.amount
                    break
                }
            }
        }
        flow.mapIndexed { idx, raw ->
            SevenDayFlowDay(
                fraction = raw.fraction,
                dayLabel = DateSyncUtils.formatHeaderDate(raw.dayStart),
                topCategory = raw.topCategoryKey?.let { CategoryCatalog.displayCategory(it, DateSyncUtils.activeIsIndonesian) },
                weekdayLabel = shortWeekday(raw.dayStart, DateSyncUtils.activeIsIndonesian),
                spendAmount = dailySpend[idx]
            )
        }
    }
    var scrubbedDayIdx by remember { mutableStateOf<Int?>(null) }
    val dayEndBalances = remember(uiState.sevenDayFlow, uiState.periodTransactions, uiState.balanceSummary.balance) {
        val flow = uiState.sevenDayFlow
        if (flow.isEmpty()) {
            emptyList()
        } else {
            val dayMs = 86_400_000L
            val dailyDeltas = LongArray(flow.size)
            for (tx in uiState.periodTransactions) {
                if (tx.type == CategoryCatalog.TYPE_TRANSFER) continue
                val signed = if (tx.type == CategoryCatalog.TYPE_INCOME) tx.amount else -tx.amount
                for (i in flow.indices) {
                    val start = flow[i].dayStart
                    val end = if (i + 1 < flow.size) flow[i + 1].dayStart else start + dayMs
                    if (tx.timestamp in start until end) {
                        dailyDeltas[i] += signed
                        break
                    }
                }
            }
            val result = LongArray(flow.size)
            var running = uiState.balanceSummary.balance
            for (i in flow.indices.reversed()) {
                result[i] = running
                running -= dailyDeltas[i]
            }
            result.toList()
        }
    }
    var balanceCardHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val balanceCardHeightDp = with(density) { balanceCardHeightPx.toDp() }
        val nonChartCardDp = 110.dp
        val minChartDp = 76.dp
        val maxChartDp = 92.dp
        val targetChartHeight = if (balanceCardHeightPx > 0) {
            val remainingForCard = maxHeight -
                HigSpace.Micro -
                balanceCardHeightDp -
                HigSpace.Base -
                HigSpace.Micro -
                bottomContentPadding
            (remainingForCard - nonChartCardDp).coerceIn(minChartDp, maxChartDp)
        } else {
            minChartDp
        }
        val adaptiveChartHeight by animateDpAsState(
            targetValue = targetChartHeight,
            animationSpec = WalletzMotion.size(),
            label = "spending_flow_adaptive_height"
        )

        LazyColumn(
            state = overviewListState,
            flingBehavior = rememberIosFlingBehavior(),
            modifier = Modifier.fillMaxSize().momentumGearShiftHaptics(overviewListState).iosScrollIndicator(overviewListState),
            contentPadding = PaddingValues(top = topContentPadding + HigSpace.Micro, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Card)
        ) {
            if (pendingDrafts.isNotEmpty()) {
                item(key = "home_auto_draft_banner", contentType = "auto_draft_banner") {
                    AutoDraftBannerCard(
                        draft = pendingDrafts.first(),
                        totalCount = pendingDrafts.size,
                        onSave = { onSaveDraft(pendingDrafts.first()) },
                        onEdit = { onEditDraft(pendingDrafts.first()) },
                        onDismiss = { onDismissDraft(pendingDrafts.first()) }
                    )
                }
            }
            item(key = "home_balance_card", contentType = "balance_card") {
                Box(
                    modifier = Modifier
                        .onSizeChanged { balanceCardHeightPx = it.height }
                        .staggeredEntrance(
                            visible = isHomeEntered,
                            index = 1,
                            durationMs = 340,
                            offsetYDp = (-18).dp,
                            initialScale = 1f
                        )
                ) {
                    BalanceHighlightCard(
                        uiState = uiState,
                        isBalanceHidden = isBalanceHidden,
                        isEntered = isHomeEntered,
                        previewBalance = scrubbedDayIdx?.let { dayEndBalances.getOrNull(it) },
                        previewLabel = scrubbedDayIdx?.let { flowDays.getOrNull(it)?.dayLabel },
                        onTogglePrivacy = onTogglePrivacy,
                        onToggleWallet = onToggleWallet,
                        onOpenManagePockets = onOpenManagePockets,
                        onOpenStats = onOpenStats,
                        onLongPressBalance = onLongPressBalance,
                        recentDeltaAmount = recentDeltaAmount,
                        recentDeltaKey = recentDeltaKey,
                        zeroSpendDays = zeroSpendDays
                    )
                }
            }
            if (!uiState.isLoading) {
                item(key = "home_spending_flow", contentType = "spending_flow") {
                    Box(
                        modifier = Modifier
                            .padding(top = HigSpace.Micro)
                            .staggeredEntrance(
                                visible = isHomeEntered,
                                index = 2,
                                durationMs = 340,
                                offsetYDp = 14.dp,
                                initialScale = 1f
                            )
                    ) {
                        SpendingFlowCard(
                            days = flowDays,
                            netCashflow = uiState.balanceSummary.income - uiState.balanceSummary.expense,
                            income = uiState.balanceSummary.income,
                            expense = uiState.balanceSummary.expense,
                            isBalanceHidden = isBalanceHidden,
                            isEntered = isHomeEntered,
                            chartHeight = adaptiveChartHeight,
                            onOpenStats = onOpenStats,
                            onScrubDayChanged = { scrubbedDayIdx = it }
                        )
                    }
                }
            }
            if (!uiState.isLoading && uiState.filteredTransactions.isNotEmpty()) {
                item(key = "home_recent_transactions", contentType = "recent_transactions") {
                    val maskedText = stringResource(R.string.masked_balance)
                    val recentItems = remember(uiState.filteredTransactions) {
                        uiState.filteredTransactions.take(5)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = HigSpace.Tight)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HigSpace.Micro, vertical = HigSpace.Tight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.home_recent_transactions),
                                style = HigType.Title3,
                                color = WalletzColors.TextPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = HigSize.ControlVisual)
                                    .clip(HigShapes.Small)
                                    .hapticClickable(onClick = onSeeAllTransactions)
                                    .padding(horizontal = HigSpace.Tight, vertical = 4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_see_all),
                                    style = HigType.Subheadline,
                                    color = WalletzColors.Info
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                HigChevron(color = WalletzColors.Info, strokeWidth = 1.6.dp)
                            }
                        }
                        HigContentCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = HigShapes.Card,
                            contentPadding = ZeroContentPadding
                        ) {
                            recentItems.forEachIndexed { idx, tx ->
                                if (idx > 0) {
                                    WalletzHairlineDivider(
                                        modifier = Modifier.padding(
                                            start = HigSize.RowTextStartWithIcon,
                                            end = HigSpace.Base
                                        )
                                    )
                                }
                                val catColor = WalletzColors.categoryColor(tx.category)
                                val isPositive = tx.type == CategoryCatalog.TYPE_INCOME ||
                                    (tx.type == CategoryCatalog.TYPE_TRANSFER && !tx.isTransferOut)
                                val signedAmt = (if (isPositive) "+" else "-") + CurrencyUtils.formatRupiah(tx.amount)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .hapticClickable(onClick = onSeeAllTransactions)
                                        .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(catColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = categoryIconRes(tx.category, tx.type == CategoryCatalog.TYPE_TRANSFER)),
                                            contentDescription = null,
                                            tint = catColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(HigSpace.Base))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.title,
                                            style = WalletzText.ItemTitle,
                                            color = WalletzColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = CategoryCatalog.displayCategory(tx.category, DateSyncUtils.activeIsIndonesian),
                                            style = WalletzText.Caption,
                                            color = WalletzColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (isBalanceHidden) maskedText else signedAmt,
                                        style = WalletzText.Amount,
                                        color = if (isPositive) WalletzColors.Income else WalletzColors.TextPrimary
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

internal val BalanceAmountBrush: Brush = Brush.verticalGradient(
    colors = listOf(WalletzColors.TextPrimary, WalletzColors.BalanceAmountBottom)
)

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun BalanceHighlightCard(
    uiState: WalletzUiState,
    isBalanceHidden: Boolean,
    isEntered: Boolean,
    previewBalance: Long? = null,
    previewLabel: String? = null,
    onTogglePrivacy: () -> Unit,
    onToggleWallet: (String) -> Unit,
    onOpenManagePockets: () -> Unit,
    onOpenStats: () -> Unit,
    onLongPressBalance: () -> Unit = {},
    recentDeltaAmount: Long? = null,
    recentDeltaKey: Int = 0,
    zeroSpendDays: Int = 0
) {
    val maskedText = stringResource(R.string.masked_balance)

    val pocketBalanceMap = remember(uiState.pocketBalances) {
        uiState.pocketBalances.associateBy { it.walletSource.lowercase() }
    }
    // Selama loading daftar pocket masih kosong: jangan pakai default (ShopeePay/OVO) karena chip yang
    // sudah dihapus pengguna akan berkedip. Baris chip disembunyikan sampai data termuat.
    val activePockets = uiState.pockets
    val useScrollRow = activePockets.size > 3
    // 1 dompet saja: baris dompet disembunyikan, blok saldo atas melebar ke bawah mengisi ruangnya.
    val isSingle = !uiState.isLoading && activePockets.size <= 1
    // Chip dompet disembunyikan -> lepas filter dompet yang mungkin masih aktif agar tidak "nyangkut".
    LaunchedEffect(isSingle, uiState.walletFilter) {
        if (isSingle && uiState.walletFilter != null) onToggleWallet(uiState.walletFilter)
    }

    val singlePocket = activePockets.firstOrNull()
    // Denyut warna angka hanya saat saldo terlihat, selesai dimuat, dan filter tidak sedang berganti.
    val pulseEnabled = !isBalanceHidden && !uiState.isLoading
    val pulseKey = listOf(
        uiState.periodMode, uiState.typeFilter,
        uiState.categoryFilter, uiState.walletFilter, uiState.isNeedsTab
    )
    // Kartu saldo + dua tile Income/Expense dikelompokkan lebih rapat (10.dp) dibanding jarak ke Spending Flow (16.dp).
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val lightShift = LocalGlassLightShiftState.current.value
    val cardHaptics = rememberWalletzHaptics()
    Box(modifier = Modifier.fillMaxWidth().clip(HigShapes.Card)) {
        CashflowMeshAura(
            income = uiState.balanceSummary.income,
            expense = uiState.balanceSummary.expense,
            modifier = Modifier.matchParentSize()
        )
    HigContentCard(
        modifier = Modifier
            .fillMaxWidth()
            .titaniumTilt3d(lightShift = lightShift, maxDeg = 1.8f)
            .opticalRimBorder(HigShapes.Card, lightShift = lightShift),
        shape = HigShapes.Card,
        contentPadding = ZeroContentPadding
    ) {
        val (totalInteraction, totalScale) = rememberPressScale(scaleDown = 0.985f)
        Column(
            modifier = Modifier
                .fillMaxWidth()

                .padding(
                    start = HigSpace.Card,
                    end = HigSpace.Card,
                    top = if (isSingle) 18.dp else HigSpace.Base,
                    bottom = if (isSingle) 22.dp else HigSpace.Base
                )
        ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val isTimeTravel = previewBalance != null && previewLabel != null && !isBalanceHidden
            val displayedBalance = if (isTimeTravel) previewBalance!! else uiState.balanceSummary.balance
            val dialBreath = remember { Animatable(1f) }
            LaunchedEffect(displayedBalance, isTimeTravel) {
                if (isTimeTravel && !WalletzMotion.isReduced) {
                    dialBreath.snapTo(1.026f)
                    dialBreath.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 520f))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isTimeTravel) {
                            stringResource(R.string.label_balance_at_day_fmt, previewLabel!!)
                        } else {
                            stringResource(R.string.label_current_balance)
                        },
                        style = WalletzText.CardTitle,
                        color = if (isTimeTravel) WalletzColors.Info else WalletzColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    BalanceDeltaGhostTag(
                        deltaAmount = recentDeltaAmount,
                        triggerKey = recentDeltaKey
                    )
                }

            }
            Spacer(modifier = Modifier.height(6.dp))
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = totalScale.value * dialBreath.value
                            scaleY = totalScale.value * dialBreath.value
                        }
                        .combinedClickable(
                            interactionSource = totalInteraction,
                            indication = null,
                            onClick = {
                                cardHaptics.tick()
                                onTogglePrivacy()
                            },
                            onLongClick = {
                                cardHaptics.heavy()
                                onLongPressBalance()
                            }
                        )
                ) {
                    MonoOdometerText(
                        text = if (isBalanceHidden) maskedText else CurrencyUtils.formatRupiah(displayedBalance),
                        numericValue = if (isBalanceHidden) 0L else displayedBalance,
                        style = WalletzText.HeroBalance,
                        color = WalletzColors.TextPrimary,
                        staggerMs = 15,
                        smallPrefix = true,
                        sizeLadder = if (isSingle) BalanceAmountLadderSingle else BalanceAmountLadder,
                        rollFromZeroOnEnter = !isBalanceHidden,
                        isEntered = isEntered,
                        brush = Brush.verticalGradient(listOf(WalletzColors.TextPrimary, WalletzColors.BalanceAmountBottom)),
                        modifier = Modifier.walletzValuePulse(
                            value = uiState.balanceSummary.balance,
                            enabled = pulseEnabled,
                            contextKey = pulseKey
                        )
                    )
                }
            }
        }

        Column {
            if (!isSingle) {
                WalletzHairlineDivider(modifier = Modifier.padding(vertical = HigSpace.Base))
                if (!uiState.isLoading) PocketChipsRow(
                    activePockets = activePockets,
                                        useScrollRow = useScrollRow,
                    isBalanceHidden = isBalanceHidden,
                    maskedText = maskedText,
                    isEntered = isEntered,
                    walletFilter = uiState.walletFilter,
                    balanceOf = { pocket -> pocketBalanceMap[pocket.name.lowercase()]?.balance ?: 0L },
                    pulseEnabled = pulseEnabled,
                    pulseKey = pulseKey,
                    onToggleWallet = onToggleWallet,
                    onOpenManagePockets = onOpenManagePockets
                )
            }

        }
        }
    }
    }

    }
}

/** Scrim hitam untuk tile Income/Expense dan Spending Flow agar tidak lebih terang dari kartu saldo (tune 0.12–0.18). */

private const val HOME_CARD_SCRIM = 0.12f

private data class SevenDayFlowDay(
    val fraction: Float,
    val dayLabel: String,
    val topCategory: String?,
    /** Nama hari singkat ("Mon" / "Sen") untuk sumbu chart. */
    val weekdayLabel: String = "",
    val spendAmount: Long = 0L
)

private fun shortWeekday(millis: Long, isIndonesian: Boolean): String {
    val locale = if (DateSyncUtils.activeIsIndonesian) java.util.Locale.forLanguageTag("id-ID") else java.util.Locale.ENGLISH
    return java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault())
        .dayOfWeek
        .getDisplayName(java.time.format.TextStyle.SHORT, locale)
}

/**
 * Label hari di bawah chart Spending Flow. Posisi tiap label dipusatkan pada titik chart
 * (titik ke-i di x = i * lebar / (jumlah - 1)), dijepit supaya tidak keluar dari kartu.
 * Hanya nama hari, tanpa nominal. TalkBack sudah membaca ringkasan dari chart, jadi label disembunyikan.
 */
@Composable
private fun SpendingFlowDayLabels(
    labels: List<String>,
    activeIdx: Int,
    modifier: Modifier = Modifier
) {
    // Label sumbu berhenti membesar di 1.3x (sama seperti label tab bar); kalau tidak, 7 label bertabrakan.
    val density = LocalDensity.current
    val cappedDensity = remember(density.density, density.fontScale) {
        Density(density.density, density.fontScale.coerceAtMost(1.3f))
    }
    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        Layout(
            content = {
                labels.forEachIndexed { i, label ->
                    val active = i == activeIdx
                    Text(
                        text = label,
                        style = HigType.Caption2.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (active) WalletzColors.TextPrimary else WalletzColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            modifier = modifier
                .fillMaxWidth()
                .clearAndSetSemantics { }
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints()) }
            val width = constraints.maxWidth
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, height) {
                val count = placeables.size.coerceAtLeast(2)
                val stepX = width.toFloat() / (count - 1).toFloat()
                placeables.forEachIndexed { i, p ->
                    val centered = i * stepX - p.width / 2f
                    val x = centered.coerceIn(0f, (width - p.width).toFloat().coerceAtLeast(0f))
                    p.place(x.roundToInt(), 0)
                }
            }
        }
    }
}

/**
 * Scroll edge effect gaya soft (HIG): konten memudar halus di tepi yang sedang bisa digulir, tanpa background solid.
 * [topFade]/[bottomFade] 0..1 dibaca saat draw sehingga animasinya tidak merekomposisi layar.
 */
internal fun Modifier.softScrollEdges(
    topFade: () -> Float,
    bottomFade: () -> Float,
    edge: Dp = 28.dp
): Modifier = this
    .graphicsLayer {
        // Layer offscreen hanya aktif saat ada fade, supaya layar yang tidak bisa digulir tidak membayar biayanya.
        compositingStrategy = if (topFade() > 0f || bottomFade() > 0f) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    .drawWithContent {
        drawContent()
        val h = edge.toPx().coerceAtMost(size.height / 2f)
        if (h <= 0f) return@drawWithContent
        val top = topFade().coerceIn(0f, 1f)
        val bottom = bottomFade().coerceIn(0f, 1f)
        if (top > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 1f - top),
                    1f to Color.Black,
                    startY = 0f,
                    endY = h
                ),
                size = Size(size.width, h),
                blendMode = BlendMode.DstIn
            )
        }
        if (bottom > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black,
                    1f to Color.Black.copy(alpha = 1f - bottom),
                    startY = size.height - h,
                    endY = size.height
                ),
                topLeft = Offset(0f, size.height - h),
                size = Size(size.width, h),
                blendMode = BlendMode.DstIn
            )
        }
    }

@Composable
private fun SpendingFlowCard(
    days: List<SevenDayFlowDay>,
    netCashflow: Long,
    income: Long,
    expense: Long,
    isBalanceHidden: Boolean,
    isEntered: Boolean,
    chartHeight: Dp = 120.dp,
    onOpenStats: () -> Unit = {},
    onScrubDayChanged: (Int?) -> Unit = {}
) {
    val haptics = rememberWalletzHaptics()
    val chartContext = androidx.compose.ui.platform.LocalContext.current
    val drawProgress = animateFloatAsState(
        targetValue = if (isEntered) 1f else 0f,
        animationSpec = WalletzMotion.flow(650),
        label = "spending_flow_progress"
    )
    // #3 Avionics Needle-Sweep lock-in tick on cold start
    var sweepTickFired by remember { mutableStateOf(false) }
    LaunchedEffect(isEntered) {
        if (isEntered && !sweepTickFired && !WalletzMotion.isReduced) {
            sweepTickFired = true
            delay(WalletzMotion.ms(520).toLong())
            haptics.tick()
            IosTockSoundEngine.playTock(chartContext)
        }
    }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var isScrubbing by remember { mutableStateOf(false) }

    val selectedDayIdx by remember(days.size) {
        derivedStateOf {
            scrubFraction?.roundToInt()?.coerceIn(0, (days.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(selectedDayIdx) {
        onScrubDayChanged(selectedDayIdx)
        if (isScrubbing && selectedDayIdx != null) {
            haptics.selection()
            IosTockSoundEngine.playTock(chartContext)
        }
    }

    LaunchedEffect(scrubFraction, isScrubbing) {
        if (!isScrubbing && scrubFraction != null) {
            delay(2400L)
            scrubFraction = null
        }
    }

    val activeDay = selectedDayIdx?.let { days.getOrNull(it) }
    val emptyDayText = stringResource(R.string.home_no_expenses)
    val defaultCaption = stringResource(R.string.home_last_7_days)
    val rightCaption = if (activeDay != null) {
        "${activeDay.dayLabel} · ${activeDay.topCategory ?: emptyDayText}"
    } else {
        defaultCaption
    }

    val lastIdx = (days.size - 1).coerceAtLeast(0)
    val maskedText = stringResource(R.string.masked_balance)
    // TalkBack: ringkasan 7 hari + aksi kustom "hari sebelumnya/berikutnya" (setara scrub dengan jari).
    val flowTitle = stringResource(R.string.label_net_cashflow)
    val flowSummary = remember(days, emptyDayText) {
        days.joinToString("; ") { "${it.dayLabel}: ${it.topCategory ?: emptyDayText}" }
    }
    val cdPrev = stringResource(R.string.cd_flow_prev_day)
    val cdNext = stringResource(R.string.cd_flow_next_day)
    val animatedIdxFloat = animateFloatAsState(
        targetValue = scrubFraction ?: lastIdx.toFloat(),
        animationSpec = if (isScrubbing) snap() else WalletzMotion.glide(),
        label = "spending_flow_scrub_idx"
    )

    val flowLightShift = LocalGlassLightShiftState.current.value
    HigContentCard(
        modifier = Modifier
            .fillMaxWidth()
            .opticalRimBorder(HigShapes.Card, lightShift = flowLightShift),
        shape = HigShapes.Card,
        showBorder = true,
        onClick = null,
        contentPadding = PaddingValues(horizontal = HigSpace.Card, vertical = HigSpace.Base)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = stringResource(R.string.label_net_cashflow),
                    style = WalletzText.CardTitle,
                    color = WalletzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isBalanceHidden && netCashflow != 0L) {
                    val netPositive = netCashflow > 0L
                    val netChipColor = if (netPositive) WalletzColors.Income else WalletzColors.Expense
                    Text(
                        text = CurrencyUtils.formatSignedRupiah(kotlin.math.abs(netCashflow), netPositive),
                        style = HigType.Caption1.tabular().copy(fontWeight = FontWeight.Medium),
                        color = netChipColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(HigShapes.Pill)
                            .background(netChipColor.copy(alpha = if (WalletzColors.isDark) 0.14f else 0.10f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            AnimatedContent(
                targetState = rightCaption,
                transitionSpec = {
                    fadeIn(WalletzMotion.enter(150)).togetherWith(fadeOut(WalletzMotion.exit(120)))
                },
                label = "spending_flow_caption"
            ) { caption ->
                Text(
                    text = caption,
                    style = HigType.Caption1.copy(
                        fontWeight = if (activeDay != null) FontWeight.Medium else FontWeight.Normal,
                        letterSpacing = 0.1.sp
                    ),
                    color = if (activeDay != null) WalletzColors.Info else WalletzColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        val subAmountColor = if (isBalanceHidden) {
            WalletzColors.MonoTextMuted
        } else {
            WalletzColors.TextPrimary.copy(alpha = if (WalletzColors.isDark) 0.88f else 0.80f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_up),
                    contentDescription = stringResource(R.string.cd_income_icon),
                    tint = if (isBalanceHidden) WalletzColors.MonoTextMuted else WalletzColors.Income,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (isBalanceHidden) maskedText else CurrencyUtils.formatRupiah(income),
                    style = WalletzText.NumericCaption.tabular(),
                    color = subAmountColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(HigShapes.Small)
                    .hapticClickable(onClick = onOpenStats)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_down),
                    contentDescription = stringResource(R.string.cd_expense_icon),
                    tint = if (isBalanceHidden) WalletzColors.MonoTextMuted else WalletzColors.Expense,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (isBalanceHidden) maskedText else CurrencyUtils.formatRupiah(expense),
                    style = WalletzText.NumericCaption.tabular(),
                    color = subAmountColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(2.dp))
                HigChevron(
                    modifier = Modifier.size(width = 5.dp, height = 9.dp),
                    color = WalletzColors.MonoTextMuted.copy(alpha = 0.8f),
                    strokeWidth = 1.5.dp
                )
            }
        }
        Spacer(modifier = Modifier.height(HigSpace.Tight))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .semantics {
                    contentDescription = "$flowTitle, $defaultCaption. $flowSummary"
                    stateDescription = rightCaption
                    customActions = listOf(
                        CustomAccessibilityAction(cdPrev) {
                            if (days.isEmpty()) return@CustomAccessibilityAction false
                            scrubFraction = ((selectedDayIdx ?: lastIdx) - 1).coerceAtLeast(0).toFloat()
                            true
                        },
                        CustomAccessibilityAction(cdNext) {
                            if (days.isEmpty()) return@CustomAccessibilityAction false
                            scrubFraction = ((selectedDayIdx ?: lastIdx) + 1).coerceAtMost(days.lastIndex).toFloat()
                            true
                        },
                    )
                }
                .pointerInput(days.size) {
                    detectTapGestures { offset ->
                        if (days.isEmpty() || size.width <= 0) return@detectTapGestures
                        val count = days.size.coerceAtLeast(2)
                        val stepX = size.width.toFloat() / (count - 1).toFloat()
                        val idx = (offset.x / stepX).roundToInt().coerceIn(0, days.lastIndex)
                        haptics.tick()
                        scrubFraction = if (selectedDayIdx == idx) null else idx.toFloat()
                    }
                }
                .pointerInput(days.size) {
                    var lastScrubDayIdx = -1
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            if (days.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                            isScrubbing = true
                            val count = days.size.coerceAtLeast(2)
                            val stepX = size.width.toFloat() / (count - 1).toFloat()
                            val frac = (startOffset.x / stepX).coerceIn(0f, days.lastIndex.toFloat())
                            scrubFraction = frac
                            val idx = frac.roundToInt().coerceIn(0, days.lastIndex)
                            lastScrubDayIdx = idx
                            haptics.tick()
                        },
                        onDragEnd = {
                            isScrubbing = false
                            scrubFraction = null
                            lastScrubDayIdx = -1
                        },
                        onDragCancel = {
                            isScrubbing = false
                            scrubFraction = null
                            lastScrubDayIdx = -1
                        }
                    ) { change, _ ->
                        change.consume()
                        if (days.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                        val count = days.size.coerceAtLeast(2)
                        val stepX = size.width.toFloat() / (count - 1).toFloat()
                        val frac = (change.position.x / stepX).coerceIn(0f, days.lastIndex.toFloat())
                        scrubFraction = frac
                        val idx = frac.roundToInt().coerceIn(0, days.lastIndex)
                        if (idx != lastScrubDayIdx) {
                            lastScrubDayIdx = idx
                            haptics.selection()
                        }
                    }
                }
                .drawWithCache {
                    val count = days.size.coerceAtLeast(2)
                    val topPad = 6.dp.toPx()
                    val bottomPad = 4.dp.toPx()
                    val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val baselineY = size.height - bottomPad
                    val stepX = size.width / (count - 1).toFloat()
                    val strokePx = 2.5.dp.toPx()
                    val guideStrokePx = 1.dp.toPx()
                    val haloIdlePx = 7.dp.toPx()
                    val haloActivePx = 8.5.dp.toPx()
                    val dotIdlePx = 3.dp.toPx()
                    val dotActivePx = 3.5.dp.toPx()

                    val glowWhite = MotionLabStore.sparklineColor(WalletzColors.isDark)
                    val glowFactor = MotionLabStore.config.sparklineGlow
                    val linePath = Path()
                    val fillPath = Path()
                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(
                            glowWhite.copy(alpha = 0.12f + 0.18f * glowFactor),
                            glowWhite.copy(alpha = 0.04f + 0.07f * glowFactor),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                    val glowBrush = Brush.horizontalGradient(
                        colors = listOf(
                            glowWhite.copy(alpha = 0.34f * glowFactor),
                            glowWhite.copy(alpha = 0.48f * glowFactor),
                            glowWhite.copy(alpha = 0.38f * glowFactor)
                        )
                    )
                    val lineBrush = Brush.horizontalGradient(
                        colors = listOf(
                            glowWhite.copy(alpha = 0.86f),
                            glowWhite.copy(alpha = 0.96f),
                            glowWhite
                        )
                    )
                    val glowStroke = Stroke(
                        width = strokePx * 2.5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val lineStroke = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )

                    onDrawBehind {
                        val dp = drawProgress.value

                        linePath.reset()
                        var prevX = 0f
                        var prevY = baselineY - days.getOrElse(0) { SevenDayFlowDay(0f, "", null) }.fraction * dp * usableH
                        linePath.moveTo(prevX, prevY)
                        for (i in 1 until count) {
                            val curX = i * stepX
                            val curY = baselineY - days.getOrElse(i) { SevenDayFlowDay(0f, "", null) }.fraction * dp * usableH
                            val midX = (prevX + curX) * 0.5f
                            linePath.cubicTo(midX, prevY, midX, curY, curX, curY)
                            prevX = curX
                            prevY = curY
                        }

                        fillPath.reset()
                        fillPath.addPath(linePath)
                        fillPath.lineTo(prevX, size.height)
                        fillPath.lineTo(0f, size.height)
                        fillPath.close()

                        // Apple Stocks-style horizontal dotted average baseline (#24)
                        val avgFrac = days.map { it.fraction }.average().toFloat().coerceIn(0f, 1f)
                        if (avgFrac > 0.03f) {
                            val avgY = topPad + usableH * (1f - avgFrac)
                            drawLine(
                                color = WalletzColors.MonoTextMuted.copy(alpha = 0.42f * dp),
                                start = Offset(0f, avgY),
                                end = Offset(size.width, avgY),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            )
                        }
                        drawPath(path = fillPath, brush = fillBrush)
                        drawPath(path = linePath, brush = glowBrush, style = glowStroke)
                        drawPath(path = linePath, brush = lineBrush, style = lineStroke)

                        if (dp > 0.05f && days.isNotEmpty()) {
                            val clampedF = animatedIdxFloat.value.coerceIn(0f, (count - 1).toFloat())
                            val lo = clampedF.toInt().coerceIn(0, count - 1)
                            val hi = (lo + 1).coerceIn(0, count - 1)
                            val t = clampedF - lo
                            val loY = baselineY - days[lo].fraction * dp * usableH
                            val hiY = baselineY - days[hi].fraction * dp * usableH
                            val smoothT = t * t * (3f - 2f * t)
                            val dotX = clampedF * stepX
                            val dotY = loY + (hiY - loY) * smoothT
                            val dotCenter = Offset(dotX, dotY)
                            val isActive = scrubFraction != null

                            if (isActive) {
                                // Cockpit Target-Lock Crosshair Reticle (vertical + horizontal + lock ring)
                                drawLine(
                                    color = glowWhite.copy(alpha = 0.42f),
                                    start = Offset(dotX, topPad),
                                    end = Offset(dotX, baselineY),
                                    strokeWidth = guideStrokePx
                                )
                                drawLine(
                                    color = glowWhite.copy(alpha = 0.28f),
                                    start = Offset(0f, dotY),
                                    end = Offset(size.width, dotY),
                                    strokeWidth = guideStrokePx,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                )
                                drawCircle(
                                    color = glowWhite.copy(alpha = 0.65f),
                                    radius = haloActivePx * 1.45f,
                                    center = dotCenter,
                                    style = Stroke(width = 1.1.dp.toPx())
                                )
                            }

                            drawCircle(
                                color = glowWhite.copy(alpha = (if (isActive) 0.24f else 0.16f) * dp),
                                radius = (if (isActive) haloActivePx else haloIdlePx) * 1.45f,
                                center = dotCenter
                            )
                            drawCircle(
                                color = glowWhite.copy(alpha = (if (isActive) 0.42f else 0.28f) * dp),
                                radius = if (isActive) haloActivePx else haloIdlePx,
                                center = dotCenter
                            )
                            drawCircle(
                                color = glowWhite.copy(alpha = 0.98f * dp),
                                radius = (if (isActive) dotActivePx else dotIdlePx) + 1.2.dp.toPx(),
                                center = dotCenter
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.98f * dp),
                                radius = if (isActive) dotActivePx else dotIdlePx,
                                center = dotCenter
                            )
                        }
                    }
                }
        ) {
            if (activeDay != null) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val density = LocalDensity.current
                    val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val tooltipMaxPx = with(density) { 156.dp.toPx() }
                    val count = days.size.coerceAtLeast(2)
                    val frac = animatedIdxFloat.value.coerceIn(0f, (count - 1).toFloat()) / (count - 1).toFloat()
                    val xPx = (frac * maxWidthPx - tooltipMaxPx * 0.5f)
                        .coerceIn(0f, (maxWidthPx - tooltipMaxPx).coerceAtLeast(0f))
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xPx.roundToInt(), 0) }
                            .widthIn(max = 156.dp)
                            .shadow(
                                elevation = 4.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.14f),
                                spotColor = Color.Black.copy(alpha = 0.14f)
                            )
                            .clip(CircleShape)
                            .background(WalletzColors.MonoSurface.copy(alpha = 0.94f))
                            .border(0.75.dp, MotionLabStore.sparklineColor(WalletzColors.isDark).copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = HigSpace.Base, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val daySpendText = when {
                            isBalanceHidden -> maskedText
                            activeDay.spendAmount <= 0L -> CurrencyUtils.formatRupiah(0L)
                            else -> "-${CurrencyUtils.formatRupiah(activeDay.spendAmount)}"
                        }
                        Text(
                            text = "${activeDay.weekdayLabel} · $daySpendText",
                            style = HigType.Caption2.tabular().copy(fontWeight = FontWeight.SemiBold),
                            color = WalletzColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(HigSpace.Micro))
        SpendingFlowDayLabels(
            labels = remember(days) { days.map { it.weekdayLabel } },
            activeIdx = selectedDayIdx ?: lastIdx
        )
    }
}

@Composable
internal fun PocketChipsRow(
    activePockets: List<PocketEntity>,
    useScrollRow: Boolean,
    isBalanceHidden: Boolean,
    maskedText: String,
    isEntered: Boolean,
    walletFilter: String?,
    balanceOf: (PocketEntity) -> Long,
    pulseEnabled: Boolean,
    pulseKey: Any?,
    onToggleWallet: (String) -> Unit,
    onOpenManagePockets: () -> Unit
) {
    // State scroll di-hoist (dipanggil tanpa syarat) supaya tidak dibuat ulang saat mode berganti
    // antara baris sama-lebar (<= 3 pocket) dan baris scroll (> 3 pocket).
    val scrollState = rememberScrollState()
    var viewportPx by remember { mutableIntStateOf(0) }
    val chipBounds = remember { mutableStateMapOf<Long, PocketChipBounds>() }
    val newChips = remember { NewItemTracker<Long>() }
    newChips.onList(activePockets.map { it.id })
    val marginPx = with(LocalDensity.current) { HigSpace.Tight.roundToPx() }

    // Mode scroll: chip terpilih yang sebagian keluar layar digeser ke area terlihat.
    val selectedPocketId = activePockets.firstOrNull {
        walletFilter != null && walletFilter.equals(it.name, ignoreCase = true)
    }?.id
    LaunchedEffect(selectedPocketId, useScrollRow) {
        val id = selectedPocketId ?: return@LaunchedEffect
        if (!useScrollRow) return@LaunchedEffect
        // Tunggu sampai ukuran viewport dan posisi chip tercatat (setelah layout).
        val viewport = snapshotFlow { viewportPx }.first { it > 0 }
        val bounds = snapshotFlow { chipBounds[id] }.filterNotNull().first()
        val target = chipScrollTarget(
            chipLeft = bounds.left,
            chipRight = bounds.right,
            scrollValue = scrollState.value,
            viewport = viewport,
            maxScroll = scrollState.maxValue,
            margin = marginPx
        )
        if (target != scrollState.value) {
            scrollState.animateScrollTo(target, animationSpec = WalletzMotion.glide())
        }
    }

    // Dynamic Pocket Chips (clean inline strip with hairline dividers if <= 3 pockets, horizontal scroll if > 3 + manage button)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!useScrollRow) Modifier.height(IntrinsicSize.Min) else Modifier)
            .animateContentSize(animationSpec = WalletzMotion.size())
            // Dipasang sebelum horizontalScroll, jadi melaporkan lebar viewport (bukan lebar konten).
            .onSizeChanged { viewportPx = it.width }
            .then(if (useScrollRow) Modifier.horizontalScroll(scrollState) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        activePockets.forEachIndexed { idx, pocket -> key(pocket.id) {

            val amount = balanceOf(pocket)
            val isSelected = walletFilter != null &&
                walletFilter.equals(pocket.name, ignoreCase = true)

            val (pocketInteraction, pocketScale) = rememberPressScale(scaleDown = 0.95f)
            val pocketIconPop = remember { androidx.compose.animation.core.Animatable(1f) }
            LaunchedEffect(isSelected) {
                if (isSelected && !WalletzMotion.isReduced) {
                    pocketIconPop.snapTo(1.20f)
                    pocketIconPop.animateTo(1f, animationSpec = WalletzMotion.pop())
                } else {
                    pocketIconPop.snapTo(1f)
                }
            }
            val pocketBgColor by animateColorAsState(
                targetValue = when {
                    isSelected -> WalletzColors.ChipSelectedBg
                    useScrollRow -> WalletzColors.FillSubtle
                    else -> Color.Transparent
                },
                animationSpec = WalletzMotion.color(),
                label = "pocket_bg_color"
            )
            val pocketBorderColor by animateColorAsState(
                targetValue = when {
                    isSelected -> WalletzColors.ChipSelectedBorder
                    useScrollRow -> WalletzColors.Separator
                    else -> Color.Transparent
                },
                animationSpec = WalletzMotion.color(),
                label = "pocket_border_color"
            )
            val pocketAmountColor by animateColorAsState(
                targetValue = when {
                    isSelected -> WalletzColors.TextPrimary
                    !isBalanceHidden && amount <= 0L -> WalletzColors.MonoTextMuted
                    else -> WalletzColors.TextPrimary
                },
                animationSpec = WalletzMotion.color(),
                label = "pocket_amount_color"
            )

            // Chip yang ditambah setelah komposisi pertama muncul dengan fade + scale kecil.
            // Chip awal dan Reduce Motion langsung di keadaan akhir.
            val isNewChip = remember { newChips.claimNew(pocket.id) }
            val appear = remember {
                androidx.compose.animation.core.Animatable(if (isNewChip && !WalletzMotion.isReduced) 0f else 1f)
            }
            LaunchedEffect(Unit) {
                if (appear.value < 1f) appear.animateTo(1f, animationSpec = WalletzMotion.pop())
            }
            DisposableEffect(pocket.id) {
                onDispose { chipBounds.remove(pocket.id) }
            }

            val walletColor = WalletzColors.pocketColor(pocket)
            val liftDp by animateDpAsState(
                targetValue = if (isSelected) (-2).dp else 0.dp,
                animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.pop(),
                label = "pocket_card_lift"
            )
            Column(
                modifier = Modifier
                    .then(
                        if (useScrollRow) Modifier.widthIn(min = 112.dp)
                        else Modifier.weight(1f)
                    )
                    .then(
                        if (useScrollRow) {
                            Modifier.onGloballyPositioned { coords ->
                                val left = coords.positionInParent().x.roundToInt()
                                val bounds = PocketChipBounds(left, left + coords.size.width)
                                if (chipBounds[pocket.id] != bounds) chipBounds[pocket.id] = bounds
                            }
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer {
                        val a = appear.value
                        alpha = a.coerceIn(0f, 1f)
                        val sc = (0.88f + 0.12f * a) * pocketScale.value
                        scaleX = sc
                        scaleY = sc
                        translationY = liftDp.toPx()
                    }
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 3.dp,
                                shape = HigShapes.Control,
                                ambientColor = walletColor.copy(alpha = 0.25f),
                                spotColor = walletColor.copy(alpha = 0.25f)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(HigShapes.Control)
                    .background(
                        if (isSelected) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    walletColor.copy(alpha = 0.16f),
                                    WalletzColors.ChipSelectedBg
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    WalletzColors.MonoSurfaceElevated,
                                    WalletzColors.MonoSurfaceElevated
                                )
                            )
                        }
                    )
                    .pressOverlay(pocketInteraction)
                    .border(
                        width = if (isSelected) 1.25.dp else 0.5.dp,
                        color = if (isSelected) walletColor.copy(alpha = 0.55f) else WalletzColors.Separator.copy(alpha = 0.45f),
                        shape = HigShapes.Control
                    )
                    .hapticClickable(
                        interactionSource = pocketInteraction,
                        indication = null,
                        haptic = HapticKind.Tick
                    ) {
                        onToggleWallet(pocket.name)
                    }
                    .padding(horizontal = HigSpace.Tight, vertical = HigSpace.Tight)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = pocketIconResByKey(pocket.iconKey)),
                        contentDescription = pocket.name,
                        tint = WalletzColors.pocketColor(pocket),
                        modifier = Modifier
                            .size(13.dp)
                            .graphicsLayer {
                                val s = pocketIconPop.value
                                scaleX = s
                                scaleY = s
                            }
                    )
                    Spacer(modifier = Modifier.width(HigSpace.Micro))
                    Text(
                        text = CategoryCatalog.displayPocketName(pocket.name, DateSyncUtils.activeIsIndonesian),
                        style = WalletzText.Chip,
                        color = WalletzColors.MonoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                MonoOdometerText(
                    text = if (isBalanceHidden) maskedText else CurrencyUtils.formatRupiah(amount),
                    numericValue = if (isBalanceHidden) 0L else amount,
                    style = WalletzText.AmountSmall,
                    color = pocketAmountColor,
                    rollFromZeroOnEnter = !isBalanceHidden,
                    isEntered = isEntered,
                    perDigitAnimation = false,
                    modifier = Modifier.walletzValuePulse(
                        value = amount,
                        enabled = pulseEnabled,
                        contextKey = pulseKey
                    )
                )
            }
        } }

        if (useScrollRow) {
            val (manageChipInteraction, manageChipScale) = rememberPressScale(scaleDown = 0.92f)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = manageChipScale.value
                        scaleY = manageChipScale.value
                    }
                    .clip(HigShapes.Control)
                    .background(WalletzColors.FillSubtle)
                    .pressOverlay(manageChipInteraction)
                    .border(1.dp, WalletzColors.Separator, HigShapes.Control)
                    .hapticClickable(
                        interactionSource = manageChipInteraction,
                        indication = null,
                        onClick = onOpenManagePockets
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = weightedIconRes(R.drawable.ic_pockets, androidx.compose.ui.text.font.FontWeight.SemiBold)),
                    contentDescription = stringResource(R.string.cd_manage_pockets),
                    tint = WalletzColors.MonoTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Batas kiri/kanan chip pocket dalam koordinat konten baris (dipakai auto-scroll ke chip terpilih). */
private data class PocketChipBounds(val left: Int, val right: Int)


@Composable
private fun AutoDraftBannerCard(
    draft: PendingDraft,
    totalCount: Int,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val isIncome = draft.type == CategoryCatalog.TYPE_INCOME
    val amountColor = if (isIncome) WalletzColors.Income else WalletzColors.Expense
    val walletLabel = CategoryCatalog.displayPocketName(draft.walletSource, DateSyncUtils.activeIsIndonesian)
    val catLabel = CategoryCatalog.displayCategory(draft.category, DateSyncUtils.activeIsIndonesian)

    HigContentCard(
        modifier = Modifier
            .fillMaxWidth()
            .opticalRimBorder(HigShapes.Card)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_receipt),
                        contentDescription = null,
                        tint = WalletzColors.Info,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.auto_draft_banner_title),
                        style = WalletzText.SectionLabel,
                        color = WalletzColors.Info
                    )
                }
                if (totalCount > 1) {
                    Text(
                        text = stringResource(R.string.auto_draft_banner_count_fmt, totalCount),
                        style = WalletzText.NumericCaption,
                        color = WalletzColors.MonoTextMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.title,
                        style = WalletzText.ItemTitle,
                        color = WalletzColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$walletLabel · $catLabel",
                        style = WalletzText.Caption,
                        color = WalletzColors.MonoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(HigSpace.Tight))
                Text(
                    text = CurrencyUtils.formatSignedRupiah(draft.amount, isIncome),
                    style = WalletzText.Amount.tabular(),
                    color = amountColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(HigShapes.Pill)
                        .background(WalletzColors.Info)
                        .hapticClickable(haptic = HapticKind.Confirm, onClick = onSave)
                        .padding(vertical = HigSpace.Tight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.btn_draft_save),
                        style = WalletzText.BodyStrong,
                        color = WalletzColors.MonoSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(HigShapes.Pill)
                        .background(WalletzColors.FillSubtle)
                        .hapticClickable(onClick = onEdit)
                        .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.btn_draft_edit),
                        style = WalletzText.BodyCompact,
                        color = WalletzColors.TextPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(HigShapes.Pill)
                        .background(WalletzColors.FillSubtle)
                        .hapticClickable(onClick = onDismiss)
                        .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.btn_draft_dismiss),
                        style = WalletzText.BodyCompact,
                        color = WalletzColors.MonoTextSecondary
                    )
                }
            }
        }
    }
}
