package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.GlassBackdrop
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigChevron
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun NeedsPagerPage(
    needsPane: ListPane,
    needsListState: LazyListState,
    backdrop: GlassBackdrop,
    needs: List<NeedEntity>,
    unfulfilledNeedsTotal: Long,
    restoreCount: Int,
    isNeedsListEntered: Boolean,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp,
    onAddNeed: () -> Unit,
    onToggleNeed: (NeedEntity, String, String, String) -> Unit,
    onEditNeed: (NeedEntity) -> Unit,
    onRequestDeleteNeed: (NeedEntity) -> Unit
) {
    val defaultNeedNote = stringResource(R.string.default_need_note)
    val needConvertedMsg = stringResource(R.string.msg_need_converted)
    val needUnlinkedMsg = stringResource(R.string.msg_need_unlinked)
    Crossfade(
        targetState = needsPane,
        animationSpec = WalletzMotion.enter(235),
        label = "needs_empty_swap"
    ) { pane ->
        if (pane == ListPane.Loading) {
            WalletzListSkeleton()
        } else if (pane == ListPane.Empty) {
            EmptyStatePanel(
                iconRes = R.drawable.ic_check_box_filled,
                title = stringResource(R.string.empty_needs_title),
                message = stringResource(R.string.empty_needs),
                actionLabel = stringResource(R.string.btn_add_need),
                onAction = onAddNeed
            )
        } else {
            var isCompletedExpanded by remember { mutableStateOf(true) }
            val (completedNeeds, activeNeeds) = remember(needs) {
                needs.partition { it.isFulfilled }
            }
            val swipeCoordinator = remember { SwipeRevealCoordinator() }
            LaunchedEffect(needsListState.isScrollInProgress) {
                if (needsListState.isScrollInProgress) {
                    swipeCoordinator.activeKey = null
                }
            }
            CompositionLocalProvider(LocalSwipeRevealCoordinator provides swipeCoordinator) {
            LazyColumn(
                flingBehavior = rememberIosFlingBehavior(),
                state = needsListState,
                modifier = Modifier.fillMaxSize().iosTopScrollEdgeFade(needsListState).momentumGearShiftHaptics(needsListState)
                        .iosScrollIndicator(needsListState),
                contentPadding = PaddingValues(top = topContentPadding + HigSpace.Tight, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.Top
            ) {
                item(key = "needs_unfulfilled_summary", contentType = "needs_summary") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = HigSpace.Base),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.needs_unfulfilled_label),
                            style = WalletzText.GroupHeader,
                            color = WalletzColors.MonoTextSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MonoOdometerText(
                            text = CurrencyUtils.formatRupiah(unfulfilledNeedsTotal),
                            numericValue = unfulfilledNeedsTotal,
                            style = WalletzText.Amount,
                            color = WalletzColors.TextPrimary,
                            perDigitAnimation = false,
                            modifier = Modifier.padding(start = HigSpace.Tight, end = HigSpace.Micro)
                        )
                    }
                }
                if (activeNeeds.isNotEmpty()) {
                    val lastActiveIdx = activeNeeds.lastIndex
                    itemsIndexed(
                        items = activeNeeds,
                        key = { _, need -> "active_need_${need.id}" },
                        contentType = { _, _ -> "active_need_item" }
                    ) { idx, need ->
                        val rowSlot = (4 + idx).coerceAtMost(11)
                        val rowShape = when {
                            lastActiveIdx == 0 -> HigShapes.Card
                            idx == 0 -> TopRowShape
                            idx == lastActiveIdx -> BottomRowShape
                            else -> RectangleShape
                        }
                        HigContentCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(placementSpec = if (WalletzMotion.isReduced) snap() else HigMotion.smooth())
                                .staggeredEntrance(
                                    visible = isNeedsListEntered,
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
                            SwipeToDeleteContainer(
                                resetKey = restoreCount,
                                confirmBeforeDismiss = true,
                                onEdit = { onEditNeed(need) },
                                onDelete = { onRequestDeleteNeed(need) }
                            ) {
                                NeedItemCard(
                                    need = need,
                                    onToggleFulfilled = {
                                        onToggleNeed(need, defaultNeedNote, needConvertedMsg, needUnlinkedMsg)
                                    },
                                    onEditClick = { onEditNeed(need) },
                                    onDelete = { onRequestDeleteNeed(need) }
                                )
                            }
                        }
                    }
                }
                if (completedNeeds.isNotEmpty()) {
                    item(key = "needs_completed_header", contentType = "needs_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = { isCompletedExpanded = !isCompletedExpanded }
                                )
                                .padding(
                                    top = if (activeNeeds.isNotEmpty()) HigSpace.Base else 0.dp,
                                    bottom = HigSpace.Tight,
                                    end = HigSpace.Micro
                                )
                                .animateItem(placementSpec = if (WalletzMotion.isReduced) snap() else HigMotion.smooth()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val chevronRot by animateFloatAsState(
                                targetValue = if (isCompletedExpanded) 0f else -90f,
                                animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.enter(200),
                                label = "needs_completed_chevron"
                            )
                            DateGroupHeader(
                                label = stringResource(R.string.needs_completed_section),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chevron_down),
                                contentDescription = null,
                                tint = WalletzColors.TextSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        rotationZ = chevronRot
                                    }
                            )
                        }
                    }
                    if (isCompletedExpanded) {
                    val lastCompletedIdx = completedNeeds.lastIndex
                    itemsIndexed(
                        items = completedNeeds,
                        key = { _, need -> "need_${need.id}" },
                        contentType = { _, _ -> "need_item" }
                    ) { idx, need ->
                        val slot = (4 + (if (activeNeeds.isNotEmpty()) 1 else 0) + idx).coerceAtMost(11)
                        val rowShape = when {
                            lastCompletedIdx == 0 -> HigShapes.Card
                            idx == 0 -> TopRowShape
                            idx == lastCompletedIdx -> BottomRowShape
                            else -> RectangleShape
                        }
                        HigContentCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(placementSpec = if (WalletzMotion.isReduced) snap() else HigMotion.smooth())
                                .staggeredEntrance(
                                    visible = isNeedsListEntered,
                                    index = slot,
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
                            SwipeToDeleteContainer(
                                resetKey = restoreCount,
                                confirmBeforeDismiss = true,
                                onEdit = { onEditNeed(need) },
                                onDelete = { onRequestDeleteNeed(need) }
                            ) {
                                NeedItemCard(
                                    need = need,
                                    onToggleFulfilled = {
                                        onToggleNeed(need, defaultNeedNote, needConvertedMsg, needUnlinkedMsg)
                                    },
                                    onEditClick = { onEditNeed(need) },
                                    onDelete = { onRequestDeleteNeed(need) }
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
}

@Composable
private fun NeedCheckboxMark(checked: Boolean, modifier: Modifier = Modifier) {
    val fill by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (WalletzMotion.isReduced) snap() else if (checked) HigMotion.snappy() else HigMotion.press(),
        label = "need_check_fill"
    )
    val tick by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (WalletzMotion.isReduced) snap() else if (checked) HigMotion.snappy() else HigMotion.press(),
        label = "need_check_tick"
    )
    val tickPath = remember { Path() }
    Canvas(modifier = modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val accent = WalletzColors.Info
        val ring = WalletzColors.TextTertiary
        val center = Offset(12f * u, 12f * u)
        val radius = 9.5f * u

        if (fill > 0.001f) {
            drawCircle(
                color = accent.copy(alpha = fill),
                radius = radius,
                center = center
            )
        }
        drawCircle(
            color = if (fill > 0.5f) accent else ring,
            radius = radius,
            center = center,
            style = Stroke(width = 1.6f * u)
        )
        if (tick > 0.001f) {
            tickPath.reset()
            val x1 = 7.8f * u
            val y1 = 12.2f * u
            val x2 = 10.6f * u
            val y2 = 15.0f * u
            val x3 = 16.4f * u
            val y3 = 9.2f * u
            tickPath.moveTo(x1, y1)
            if (tick <= 0.45f) {
                val t = tick / 0.45f
                tickPath.lineTo(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
            } else {
                val t = (tick - 0.45f) / 0.55f
                tickPath.lineTo(x2, y2)
                tickPath.lineTo(x2 + (x3 - x2) * t, y2 + (y3 - y2) * t)
            }
            drawPath(
                path = tickPath,
                color = Color.White,
                style = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NeedItemCard(
    need: NeedEntity,
    onToggleFulfilled: () -> Unit,
    onEditClick: () -> Unit,
    onDelete: () -> Unit
) {
    val haptics = rememberWalletzHaptics()
    val rowContextMenu = LocalRowContextMenu.current
    var rowBounds by remember { mutableStateOf<Rect?>(null) }
    val (cardInteraction, cardScale) = rememberPressScale(scaleDown = 0.98f)
    val (checkInteraction, checkScale) = rememberPressScale(scaleDown = 0.85f)

    // Umpan balik fisik saat dicentang: kotak "mengunci" (pop) dan kartu sedikit menekan lalu kembali.
    // Komposisi pertama dilewati supaya need yang memang sudah tercentang tidak berdenyut saat muncul / di-scroll.
    val checkPop = remember { Animatable(1f) }
    val cardPulse = remember { Animatable(1f) }
    var effectSettled by remember { mutableStateOf(false) }
    LaunchedEffect(need.isFulfilled) {
        if (!effectSettled) {
            effectSettled = true
            return@LaunchedEffect
        }
        if (need.isFulfilled) {
            launch {
                checkPop.snapTo(0.78f)
                checkPop.animateTo(1f, WalletzMotion.pop())
            }
            launch {
                cardPulse.snapTo(0.985f)
                cardPulse.animateTo(1f, WalletzMotion.pop())
            }
        }
    }
    val toggleCd = stringResource(R.string.cd_toggle_need)

    val cardAlpha by animateFloatAsState(
        targetValue = if (need.isFulfilled) 0.86f else 1f,
        animationSpec = if (WalletzMotion.isReduced) {
            snap()
        } else {
            tween(
                durationMillis = WalletzMotion.ms(220),
                delayMillis = WalletzMotion.ms(if (need.isFulfilled) 130 else 0),
                easing = EaseInOutCubic
            )
        },
        label = "need_card_alpha"
    )
    val textColor by animateColorAsState(
        targetValue = if (need.isFulfilled) WalletzColors.TextSecondary else WalletzColors.TextPrimary,
        animationSpec = if (WalletzMotion.isReduced) {
            snap()
        } else {
            tween(
                durationMillis = WalletzMotion.ms(210),
                delayMillis = WalletzMotion.ms(if (need.isFulfilled) 95 else 0),
                easing = EaseInOutCubic
            )
        },
        label = "need_text_color"
    )
    val strikeProgress by animateFloatAsState(
        targetValue = if (need.isFulfilled) 1f else 0f,
        animationSpec = WalletzMotion.enter(
            durationMs = 240,
            delayMs = if (need.isFulfilled) 75 else 0
        ),
        label = "need_strike_progress"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) rowBounds = coords.boundsInRoot()
            }
            .graphicsLayer {
                scaleX = cardScale.value * cardPulse.value
                scaleY = cardScale.value * cardPulse.value
                alpha = cardAlpha
            }
            .combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = {
                    haptics.click()
                    onEditClick()
                },
                onLongClick = {
                    haptics.heavy()
                    rowContextMenu?.show(
                        bounds = rowBounds,
                        preview = { NeedItemPreview(need = need) },
                        onEdit = onEditClick,
                        onDelete = onDelete
                    )
                }
            )
            // Padding dikurangi sebesar tepi area sentuh checkbox (48dp vs kotak visual 36dp = 6dp per sisi)
            // supaya posisi checkbox dan tinggi kartu tidak berubah.
            .padding(
                start = HigSpace.Base - NeedCheckHitInset,
                end = HigSpace.Base,
                top = HigSpace.Base - NeedCheckHitInset / 2,
                bottom = HigSpace.Base - NeedCheckHitInset / 2
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Area sentuh 48dp membungkus kotak visual 36dp. Hanya kotak visual yang beranimasi, jadi area
        // sentuh tidak ikut mengecil saat ditekan.
        Box(
            modifier = Modifier
                .size(HigSize.MinTouch)
                .hapticClickable(
                    interactionSource = checkInteraction,
                    indication = null,
                    onClick = onToggleFulfilled
                )
                .semantics {
                    contentDescription = toggleCd
                    role = Role.Checkbox
                    toggleableState = if (need.isFulfilled) ToggleableState.On else ToggleableState.Off
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        scaleX = checkScale.value * checkPop.value
                        scaleY = checkScale.value * checkPop.value
                    }
                    .clip(HigShapes.Small),
                contentAlignment = Alignment.Center
            ) {
                NeedCheckboxMark(checked = need.isFulfilled)
            }
        }

        Spacer(modifier = Modifier.width(HigSpace.Base - NeedCheckHitInset))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = need.name,
                style = WalletzText.ItemTitle,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.drawWithContent {
                    drawContent()
                    if (strikeProgress > 0.001f) {
                        val y = size.height * 0.54f
                        val endX = size.width * strikeProgress
                        drawLine(
                            color = textColor,
                            start = Offset(0f, y),
                            end = Offset(endX, y),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(HigSpace.Micro))
            val isNeutralNeedCat = WalletzColors.isNeutralCategory(need.category)
            val needCatColor = WalletzColors.categoryColor(need.category)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
            ) {
                Icon(
                    painter = painterResource(id = categoryIconRes(need.category)),
                    contentDescription = null,
                    tint = if (isNeutralNeedCat) WalletzColors.MonoTextSecondary else needCatColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = CategoryCatalog.displayCategory(need.category, DateSyncUtils.activeIsIndonesian),
                    style = WalletzText.Caption,
                    color = WalletzColors.MonoTextSecondary
                )

            }
        }

        Text(
            text = CurrencyUtils.formatRupiah(need.estimatedCost),
            style = WalletzText.Amount,
            maxLines = 1,
            softWrap = false,
            color = textColor
        )
    }
}

/** Selisih tepi area sentuh checkbox Need (48dp) terhadap kotak visualnya (36dp), per sisi. */
private val NeedCheckHitInset = (HigSize.MinTouch - 36.dp) / 2



@Composable
private fun NeedItemPreview(need: NeedEntity) {
    val textColor = if (need.isFulfilled) WalletzColors.TextSecondary else WalletzColors.TextPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = HigSpace.Base - NeedCheckHitInset,
                end = HigSpace.Base,
                top = HigSpace.Base - NeedCheckHitInset / 2,
                bottom = HigSpace.Base - NeedCheckHitInset / 2
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(HigSize.MinTouch), contentAlignment = Alignment.Center) {
            NeedCheckboxMark(checked = need.isFulfilled)
        }
        Spacer(modifier = Modifier.width(HigSpace.Base - NeedCheckHitInset))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = need.name,
                style = WalletzText.ItemTitle,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(HigSpace.Micro))
            val isNeutralNeedCat = WalletzColors.isNeutralCategory(need.category)
            val needCatColor = WalletzColors.categoryColor(need.category)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
            ) {
                Icon(
                    painter = painterResource(id = categoryIconRes(need.category)),
                    contentDescription = null,
                    tint = if (isNeutralNeedCat) WalletzColors.MonoTextSecondary else needCatColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = CategoryCatalog.displayCategory(need.category, DateSyncUtils.activeIsIndonesian),
                    style = WalletzText.Caption,
                    color = WalletzColors.MonoTextSecondary
                )
            }
        }
        Text(
            text = CurrencyUtils.formatRupiah(need.estimatedCost),
            style = WalletzText.Amount,
            maxLines = 1,
            softWrap = false,
            color = textColor
        )
    }
}
