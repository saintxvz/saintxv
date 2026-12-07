package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.ui.PeriodMode
import com.walletz.app.ui.WalletzUiState
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.HigSpace
import androidx.compose.ui.text.font.FontWeight
import com.walletz.app.ui.hig.tabular
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CategoryStat
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.ui.compose.HapticKind
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.walletz.app.data.WalletzDatabase
import com.walletz.app.ui.hig.GlassButton
import com.walletz.app.ui.hig.HigChevron
import com.walletz.app.util.MonthlyRecapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CategoryStatsSheet(
    visible: Boolean = true,
    uiState: WalletzUiState,
    onViewCategoryTransactions: (String) -> Unit = {},
    onStepMonth: (Int) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberWalletzHaptics()
    var selectedSlice by remember { mutableIntStateOf(-1) }
    var isExportingRecap by remember { mutableStateOf(false) }

    val scopeLabel = when (uiState.periodMode) {
        PeriodMode.ALL -> stringResource(R.string.scope_cumulative)
        PeriodMode.CURRENT_MONTH -> DateSyncUtils.formatMonthLabel(uiState.activeMonthAnchorMillis)
    }
    val totalExpenseFormatted = CurrencyUtils.formatRupiah(uiState.balanceSummary.expense)

    WalletzModalBottomSheet(
        visible = visible,
        allowHalfDetent = true,
        shrinkBackdrop = false,
        onDismissRequest = onDismiss,
        containerColor = WalletzColors.MonoSurface,
        contentColor = WalletzColors.TextPrimary,
        scrimColor = WalletzBlur.scrimColor,
        dragHandle = {
            WalletzDragHandle()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = HigSpace.Section, vertical = HigSpace.Tight),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.dialog_stats_title),
                    style = WalletzText.Title,
                    color = WalletzColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    backdrop = currentWalletzBackdrop(),
                    onClick = onDismiss,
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

            if (uiState.expenseStats.size <= 3 && uiState.expenseStats.isNotEmpty()) {
                val fullSubtitle = stringResource(R.string.stats_total_fmt, scopeLabel, totalExpenseFormatted)
                val amountStart = fullSubtitle.lastIndexOf(totalExpenseFormatted)
                val styledSubtitle = buildAnnotatedString {
                    if (amountStart >= 0) {
                        append(fullSubtitle.substring(0, amountStart))
                        withStyle(
                            SpanStyle(
                                color = WalletzColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(totalExpenseFormatted)
                        }
                        append(fullSubtitle.substring(amountStart + totalExpenseFormatted.length))
                    } else {
                        append(fullSubtitle)
                    }
                }
                Text(
                    text = styledSubtitle,
                    style = WalletzText.NumericCaption.tabular(),
                    color = WalletzColors.MonoTextSecondary
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .hapticClickable(
                                enabled = uiState.canStepMonthBackward,
                                haptic = HapticKind.Selection
                            ) { onStepMonth(-1) },
                        contentAlignment = Alignment.Center
                    ) {
                        HigChevron(
                            pointsEnd = false,
                            color = if (uiState.canStepMonthBackward) WalletzColors.Info else WalletzColors.TextDisabled
                        )
                    }
                    Text(
                        text = scopeLabel,
                        style = WalletzText.NumericCaption.tabular(),
                        color = WalletzColors.MonoTextSecondary
                    )
                    if (uiState.periodMode == PeriodMode.CURRENT_MONTH) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .hapticClickable(
                                    enabled = uiState.canStepMonthForward,
                                    haptic = HapticKind.Selection
                                ) { onStepMonth(1) },
                            contentAlignment = Alignment.Center
                        ) {
                            HigChevron(
                                pointsEnd = true,
                                color = if (uiState.canStepMonthForward) WalletzColors.Info else WalletzColors.TextDisabled
                            )
                        }
                    }
                }
            }

            if (uiState.expenseStats.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = HigSpace.Hero),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.empty_category_stats),
                        style = WalletzText.BodyCompact,
                        color = WalletzColors.MonoTextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                if (uiState.expenseStats.size > 3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = HigSpace.Micro),
                        contentAlignment = Alignment.Center
                    ) {
                        DonutChart(
                            stats = uiState.expenseStats,
                            totalLabel = totalExpenseFormatted,
                            subtitleLabel = stringResource(
                                R.string.stats_donut_categories_fmt,
                                uiState.expenseStats.size
                            ),
                            selectedIndex = selectedSlice,
                            onSliceSelected = { selectedSlice = it },
                            contentDesc = stringResource(R.string.cd_donut_chart),
                            chartSize = 206.dp
                        )
                    }
                }

                LazyColumn(
                    flingBehavior = rememberIosFlingBehavior(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                ) {
                    // key = kategori (unik per baris) supaya state/animasi baris tidak menempel ke item lain saat urutan berubah.
                    itemsIndexed(uiState.expenseStats, key = { _, stat -> stat.category }) { index, stat ->
                        CategoryStatItemRow(
                            index = index,
                            stat = stat,
                            isHighlighted = index == selectedSlice,
                            onClick = {
                                selectedSlice = if (selectedSlice == index) -1 else index
                            }
                        )
                    }
                }
            }

            val selectedCat = uiState.expenseStats.getOrNull(selectedSlice)?.category
            if (selectedCat != null) {
                GlassButton(
                    text = stringResource(R.string.btn_view_category_tx),
                    onClick = {
                        onDismiss()
                        onViewCategoryTransactions(selectedCat)
                    },
                    backdrop = currentWalletzBackdrop(),
                    modifier = Modifier.fillMaxWidth(),
                    prominent = true,
                    useBackdrop = false
                )
            }

            GlassButton(
                text = stringResource(R.string.btn_save_monthly_recap),
                onClick = {
                    if (!isExportingRecap) {
                        isExportingRecap = true
                        scope.launch {
                            val allTx = withContext(Dispatchers.IO) {
                                WalletzDatabase.getInstance(context).walletzDao().getAllTransactionsOnce()
                            }
                            val result = withContext(Dispatchers.IO) {
                                MonthlyRecapRenderer.renderAndSaveToGallery(
                                    context = context,
                                    transactions = allTx,
                                    anchorMillis = uiState.activeMonthAnchorMillis,
                                    isIndonesian = DateSyncUtils.activeIsIndonesian,
                                    isDark = WalletzColors.isDark
                                )
                            }
                            isExportingRecap = false
                            result.onSuccess { fileName ->
                                haptics.confirm()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.msg_recap_saved_fmt, fileName),
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure {
                                haptics.reject()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.msg_recap_failed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                },
                backdrop = currentWalletzBackdrop(),
                modifier = Modifier.fillMaxWidth(),
                prominent = false,
                enabled = !isExportingRecap,
                useBackdrop = false,
                leading = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_file_download),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )

            Spacer(modifier = Modifier.height(HigSpace.Tight))
        }
    }
}

@Composable
private fun CategoryStatItemRow(
    index: Int,
    stat: CategoryStat,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    val (rowInteraction, rowScale) = rememberPressScale(scaleDown = 0.98f)
    val bgColor by animateColorAsState(
        targetValue = if (isHighlighted) WalletzColors.FillMuted else WalletzColors.FillSubtle,
        animationSpec = WalletzMotion.color(200),
        label = "stat_row_bg"
    )

    val barFill = remember { Animatable(0f) }
    val targetFraction = (stat.percentage / 100f).coerceIn(0.02f, 1f)
    LaunchedEffect(targetFraction) {
        barFill.animateTo(
            targetValue = targetFraction,
            animationSpec = WalletzMotion.flow(durationMs = 520, delayMs = (index * 60).coerceAtMost(360))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale.value
                scaleY = rowScale.value
            }
            .clip(HigShapes.Control)
            .background(bgColor)
            .hapticClickable(
                interactionSource = rowInteraction,
                indication = null,
                haptic = HapticKind.Tick,
                onClick = onClick
            )
            .padding(horizontal = HigSpace.Base, vertical = HigSpace.Base),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(WalletzColors.categoryColor(stat.category))
            )
            Spacer(modifier = Modifier.width(HigSpace.Tight))
            Text(
                text = CategoryCatalog.displayCategory(stat.category, DateSyncUtils.activeIsIndonesian),
                style = WalletzText.ItemTitleCompact,
                color = WalletzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = WalletzColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(CurrencyUtils.formatRupiah(stat.totalAmount))
                    }
                    withStyle(
                        SpanStyle(
                            color = WalletzColors.MonoTextMuted,
                            fontWeight = FontWeight.Normal
                        )
                    ) {
                        append(" (${stat.percentage}%)")
                    }
                },
                style = WalletzText.AmountSmall.tabular()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(WalletzColors.TextPrimary.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = barFill.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(RoundedCornerShape(3.dp))
                    .background(WalletzColors.categoryColor(stat.category))
            )
        }
    }
}

