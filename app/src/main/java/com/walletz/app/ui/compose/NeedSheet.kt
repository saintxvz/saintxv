package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.hig.HigSize
import androidx.compose.material3.MaterialTheme
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NeedSheet(
    visible: Boolean = true,
    existing: NeedEntity?,
    onDismiss: () -> Unit,
    onSaveNeed: (existing: NeedEntity?, name: String, cost: Long, category: String) -> Unit,
    recentTransactions: List<TransactionEntity> = emptyList(),
    sheetModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberWalletzHaptics()
    val scope = rememberCoroutineScope()
    var saved by rememberSaveable { mutableStateOf(false) }
    // Lihat catatan di TransactionSheet: jangan buka ulang form yang sudah tersimpan.
    LaunchedEffect(Unit) { if (saved) onDismiss() }
    val isEdit = existing != null && existing.id > 0L
    val initialIsAdd = remember { existing == null }

    // Kategori di luar daftar standar (mis. hasil impor) dipertahankan: ditaruh di depan daftar seperti
    // TransactionSheet, bukan diganti diam-diam ke kategori pertama saat simpan.
    val categories = remember(existing?.category, recentTransactions) {
        val base = CategoryPreferences.orderByFrequency(
            availableCategories = CategoryCatalog.NEED_CATEGORIES,
            transactions = recentTransactions,
            txType = CategoryCatalog.TYPE_EXPENSE
        )
        val exCat = existing?.category?.takeIf { it.isNotBlank() }
        if (exCat != null && exCat !in base) listOf(exCat) + base else base
    }
    val initialCostText = remember(existing) {
        if (existing != null) CurrencyUtils.formatPlainNumber(existing.estimatedCost) else ""
    }
    val initialCategory = remember(existing) {
        existing?.category?.takeIf { it.isNotBlank() }
            ?: CategoryPreferences.resolveDefaultCategory(
                context = context,
                prefKey = "need",
                availableCategories = categories,
                transactions = recentTransactions,
                txType = CategoryCatalog.TYPE_EXPENSE
            )
    }
    var nameText by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var costText by rememberSaveable { mutableStateOf(initialCostText) }
    var selectedCategory by rememberSaveable { mutableStateOf(initialCategory) }
    var userPickedCategory by rememberSaveable { mutableStateOf(isEdit) }
    var quantity by rememberSaveable { mutableIntStateOf(1) }
    var qtyWallTick by remember { mutableIntStateOf(0) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var costError by remember { mutableStateOf<String?>(null) }
    var errorTick by remember { mutableIntStateOf(0) }

    val isDirty = !saved && (
        if (isEdit) {
            nameText != existing.name ||
                costText != initialCostText ||
                selectedCategory != initialCategory
        } else {
            nameText.isNotBlank() || costText.isNotBlank()
        }
        )
    val guard = rememberWalletzSheetGuard(isDirty = isDirty)
    val closeSheet: () -> Unit = { guard.hideAndDismiss(onDismiss) }
    val finishSave: () -> Unit = {
        saved = true
        guard.allowHide()
        scope.launch {
            delay(90)
            haptics.confirm()
            delay(150)
            onDismiss()
        }
    }

    WalletzModalBottomSheet(
        visible = visible,
        onDismissRequest = {
            if (isDirty && !guard.isBypassed) guard.requestDiscard() else onDismiss()
        },
        containerColor = WalletzColors.MonoSurface,
        contentColor = WalletzColors.TextPrimary,
        scrimColor = WalletzBlur.scrimColor,
        dragHandle = {
            WalletzDragHandle()
        },
        sheetModifier = sheetModifier,
        morphFromFab = !isEdit,
        headerTintColor = WalletzColors.categoryColor(selectedCategory)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .iosDragToDismissKeyboard()
                .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFlingBehavior())
                .padding(horizontal = HigSpace.Section, vertical = HigSpace.Micro),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
        ) {
            val needSaveShakeTick = rememberErrorShakeTick(null, errorTick)
            val triggerNeedSave: () -> Unit = {
                if (!saved) {
                    val trimmedName = nameText.trim()
                    if (trimmedName.isEmpty()) {
                        nameError = context.getString(R.string.err_name_required)
                        errorTick++
                    } else {
                        when (val parsed = CurrencyUtils.parseAmountDetailed(costText, allowNegative = false)) {
                            is CurrencyUtils.ParseResult.Empty,
                            is CurrencyUtils.ParseResult.Invalid -> {
                                costError = context.getString(R.string.err_amount_positive)
                                errorTick++
                            }
                            is CurrencyUtils.ParseResult.Overflow -> {
                                costError = context.getString(R.string.err_amount_overflow)
                                errorTick++
                            }
                            is CurrencyUtils.ParseResult.Success -> {
                                if (parsed.amount <= 0L) {
                                    costError = context.getString(R.string.err_amount_positive)
                                    errorTick++
                                } else {
                                    val safeCategory = selectedCategory.takeIf { it.isNotBlank() && it in categories } ?: "Other"
                                    CategoryPreferences.saveLastUsedCategory(context, "need", safeCategory)
                                    if (isEdit || quantity <= 1) {
                                        onSaveNeed(existing, trimmedName, parsed.amount, safeCategory)
                                    } else {
                                        for (i in 1..quantity) {
                                            onSaveNeed(null, "$trimmedName #$i", parsed.amount, safeCategory)
                                        }
                                    }
                                    finishSave()
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    backdrop = currentWalletzBackdrop(),
                    onClick = { if (!saved) closeSheet() },
                    label = stringResource(R.string.btn_cancel),
                    useBackdrop = false
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close_hig),
                        contentDescription = null,
                        tint = WalletzColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(if (isEdit) R.string.dialog_need_edit else R.string.dialog_need_new),
                    style = WalletzText.Title,
                    color = WalletzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = HigSpace.Tight)
                )
                GlassIconButton(
                    backdrop = currentWalletzBackdrop(),
                    onClick = triggerNeedSave,
                    label = stringResource(R.string.btn_save),
                    accent = MaterialTheme.colorScheme.primary,
                    useBackdrop = false,
                    modifier = Modifier.walletzShake(needSaveShakeTick)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                MonoHeroAmountField(
                    value = costText,
                    onValueChange = {
                        costText = it
                        if (costError != null) costError = null
                    },
                    errorText = costError,
                    shakeTrigger = errorTick,
                    autoFocus = initialIsAdd
                )
                if (!isEdit) {
                    Text(
                        text = stringResource(R.string.label_need_per_item),
                        style = WalletzText.NumericCaption,
                        color = WalletzColors.MonoTextMuted
                    )
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val needPresetScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(needPresetScroll),
                        horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val presets = listOf(
                            context.getString(R.string.preset_amount_10k) to 10_000L,
                            context.getString(R.string.preset_amount_20k) to 20_000L,
                            context.getString(R.string.preset_amount_50k) to 50_000L,
                            context.getString(R.string.preset_amount_100k) to 100_000L
                        )
                        presets.forEach { (label, delta) ->
                            val (pillInteraction, pillScale) = rememberPressScale(scaleDown = 0.92f)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = HigSize.MinTouch)
                                    .hapticClickable(
                                        interactionSource = pillInteraction,
                                        indication = null
                                    ) {
                                        val current = CurrencyUtils.parseAmount(costText, allowNegative = false)
                                        val next = (current + delta).coerceAtMost(1_000_000_000_000_000L)
                                        haptics.selection()
                                        costText = CurrencyUtils.formatPlainNumber(next)
                                        costError = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = pillScale.value
                                            scaleY = pillScale.value
                                        }
                                        .clip(HigShapes.Pill)
                                        .background(WalletzColors.FillSubtle)
                                        .border(1.dp, WalletzColors.FillMuted, HigShapes.Pill)
                                        .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight)
                                ) {
                                    Text(
                                        text = label,
                                        style = WalletzText.NumericCaption,
                                        color = WalletzColors.MonoTextSecondary
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(HigSpace.Micro))
                        val (resetInteraction, resetScale) = rememberPressScale(scaleDown = 0.92f)
                        Box(
                            modifier = Modifier
                                .heightIn(min = HigSize.MinTouch)
                                .hapticClickable(
                                    interactionSource = resetInteraction,
                                    indication = null
                                ) {
                                    costText = ""
                                    costError = null
                                }
                                .padding(horizontal = HigSpace.Tight),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.btn_reset),
                                style = WalletzText.NumericCaption,
                                color = WalletzColors.MonoTextMuted,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = resetScale.value
                                    scaleY = resetScale.value
                                }
                            )
                        }
                    }
                }
            }

            MonoTextField(
                value = nameText,
                onValueChange = {
                    nameText = it
                    if (nameError != null) nameError = null
                    if (!userPickedCategory) {
                        CategoryCatalog.suggestCategoryForTitle(it, CategoryCatalog.TYPE_EXPENSE)?.let { suggested ->
                            if (suggested in categories) selectedCategory = suggested
                        }
                    }
                },
                placeholder = stringResource(R.string.hint_need_name),
                errorText = nameError,
                shakeTrigger = errorTick
            )

            MonoCategoryChipRow(
                label = stringResource(R.string.label_category),
                categories = categories,
                selectedCategory = selectedCategory,
                onSelect = {
                    selectedCategory = it
                    userPickedCategory = true
                },
                topCount = 2,
                horizontalBleed = HigSpace.Section,
                labelForCategory = { CategoryCatalog.displayCategoryShort(it, DateSyncUtils.activeIsIndonesian) }
            )

            if (!isEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_need_quantity),
                        style = WalletzText.SectionLabel
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(HigSize.MinTouch)
                                .rubberWallRecoil(qtyWallTick)
                                .hapticClickable {
                                    if (quantity > 1) {
                                        quantity--
                                    } else {
                                        haptics.rigid()
                                        qtyWallTick++
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(WalletzColors.MonoSurfaceGlow)
                                    .border(1.dp, WalletzColors.MonoBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "−",
                                    style = WalletzText.BodyStrong,
                                    color = if (quantity > 1) WalletzColors.TextPrimary else WalletzColors.MonoTextMuted
                                )
                            }
                        }
                        Text(
                            text = "×$quantity",
                            style = WalletzText.AmountLarge,
                            color = WalletzColors.TextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .size(HigSize.MinTouch)
                                .hapticClickable(enabled = quantity < 20) {
                                    if (quantity < 20) quantity++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(WalletzColors.MonoSurfaceGlow)
                                    .border(1.dp, WalletzColors.MonoBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    style = WalletzText.BodyStrong,
                                    color = if (quantity < 20) WalletzColors.TextPrimary else WalletzColors.MonoTextMuted
                                )
                            }
                        }
                    }
                }
            }

            if (!isEdit && quantity > 1) {
                val perItem = CurrencyUtils.parseAmount(costText, allowNegative = false)
                if (perItem > 0L) {
                    val total = perItem * quantity.toLong()
                    Text(
                        text = stringResource(
                            R.string.need_quantity_preview_fmt,
                            quantity,
                            CurrencyUtils.formatRupiah(perItem),
                            CurrencyUtils.formatRupiah(total)
                        ),
                        style = WalletzText.NumericCaption,
                        color = WalletzColors.MonoTextSecondary
                    )
                }
            }

            IosKeyboardAccessoryBar(
                onAddDelta = { delta ->
                    val current = CurrencyUtils.parseAmount(costText, allowNegative = false)
                    val next = (current + delta).coerceAtMost(1_000_000_000_000_000L)
                    costText = CurrencyUtils.formatPlainNumber(next)
                    costError = null
                },
                onAppendTripleZero = {
                    val current = CurrencyUtils.parseAmount(costText, allowNegative = false)
                    val next = (if (current == 0L) 1_000L else current * 1_000L).coerceAtMost(1_000_000_000_000_000L)
                    costText = CurrencyUtils.formatPlainNumber(next)
                    costError = null
                },
                onDone = triggerNeedSave
            )
            Spacer(modifier = Modifier.height(HigSpace.Micro))
        }
    }

    if (guard.isDiscardPromptVisible) {
        DiscardChangesDialog(onKeepEditing = guard::keepEditing, onDiscard = closeSheet)
    }
}

/** Saver untuk state map String→String (pasangan kunci, nilai disimpan berurutan dalam satu daftar). */
internal val StringStateMapSaver: Saver<SnapshotStateMap<String, String>, ArrayList<String>> = Saver(
    save = { map ->
        ArrayList<String>(map.size * 2).also { out ->
            map.forEach { (k, v) ->
                out.add(k)
                out.add(v)
            }
        }
    },
    restore = { list ->
        mutableStateMapOf<String, String>().also { map ->
            var i = 0
            while (i + 1 < list.size) {
                map[list[i]] = list[i + 1]
                i += 2
            }
        }
    }
)

/** Saver untuk state map String→Boolean: hanya kunci yang bernilai true yang disimpan. */
internal val FlagStateMapSaver: Saver<SnapshotStateMap<String, Boolean>, ArrayList<String>> = Saver(
    save = { map -> ArrayList(map.filterValues { it }.keys) },
    restore = { list ->
        mutableStateMapOf<String, Boolean>().also { map -> list.forEach { map[it] = true } }
    }
)
