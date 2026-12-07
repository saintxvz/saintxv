package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.WalletzUiState
import com.walletz.app.ui.hig.HigSize
import androidx.compose.material3.MaterialTheme
import com.walletz.app.ui.hig.GlassButton
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.BalanceCalculator
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.ui.compose.HapticKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import com.walletz.app.data.MerchantMemoryStore
import com.walletz.app.util.NaturalTxParser

@Composable
fun TransactionSheet(
    visible: Boolean = true,
    existing: TransactionEntity?,
    uiState: WalletzUiState,
    defaultType: String = CategoryCatalog.TYPE_EXPENSE,
    onDismiss: () -> Unit,
    onSaveTransaction: (
        existingId: Long?,
        existingTransferGroupId: String?,
        title: String,
        amount: Long,
        type: String,
        category: String,
        note: String,
        timestamp: Long,
        needId: Long?,
        walletSource: String
    ) -> Unit,
    onSaveTransfer: (
        existingGroupId: String?,
        existingSingleId: Long?,
        title: String,
        amount: Long,
        fromWallet: String,
        toWallet: String,
        note: String,
        timestamp: Long
    ) -> Unit,
    // Hanya dipakai di mode edit: meminta konfirmasi hapus transaksi ini (null = tombol disembunyikan).
    onDelete: (() -> Unit)? = null,
    sheetModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dialogContext = rememberDialogContext()
    val haptics = rememberWalletzHaptics()
    val scope = rememberCoroutineScope()
    // rememberSaveable: input yang belum disimpan bertahan saat Activity dibuat ulang (rotasi, ganti tema).
    var saved by rememberSaveable { mutableStateOf(false) }
    // Bila Activity dibuat ulang tepat setelah simpan (saat animasi tutup berjalan), data sudah tersimpan:
    // tutup sheet alih-alih membuka ulang form terisi yang bisa tersimpan dobel.
    LaunchedEffect(Unit) { if (saved) onDismiss() }

    val isEdit = existing != null && existing.id > 0L
    val initialIsAdd = remember { existing == null }
    val activePockets = uiState.pockets.ifEmpty { CategoryCatalog.defaultPocketEntities() }
    val defaultWallet = activePockets.first().name

    val initialType = existing?.type ?: defaultType
    val initialFromWallet = remember(existing, uiState.walletFilter, defaultWallet) {
        if (existing != null) {
            if (existing.type == CategoryCatalog.TYPE_TRANSFER) {
                val mainW = CategoryCatalog.normalizeWalletSource(existing.walletSource)
                val peerW = CategoryCatalog.normalizeWalletSource(existing.transferPeerWallet)
                if (existing.isTransferOut) mainW else peerW
            } else {
                CategoryCatalog.normalizeWalletSource(existing.walletSource)
            }
        } else if (uiState.walletFilter != null) {
            CategoryCatalog.normalizeWalletSource(uiState.walletFilter)
        } else {
            defaultWallet
        }
    }
    val initialToWallet = remember(existing, initialFromWallet, activePockets) {
        if (existing != null && existing.type == CategoryCatalog.TYPE_TRANSFER) {
            val mainW = CategoryCatalog.normalizeWalletSource(existing.walletSource)
            val peerW = CategoryCatalog.normalizeWalletSource(existing.transferPeerWallet)
            if (existing.isTransferOut) peerW else mainW
        } else {
            defaultOtherWallet(initialFromWallet, activePockets)
        }
    }
    val initialTimestamp = remember(existing) {
        when {
            existing != null && existing.timestamp > 0L -> existing.timestamp
            else -> DateSyncUtils.nowMillis()
        }
    }

    var selectedType by rememberSaveable { mutableStateOf(initialType) }
    var selectedWallet by rememberSaveable { mutableStateOf(initialFromWallet) }
    var selectedToWallet by rememberSaveable { mutableStateOf(initialToWallet) }
    var titleText by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    val initialAmountText = remember(existing) {
        if (existing != null) CurrencyUtils.formatPlainNumber(existing.amount) else ""
    }
    val initialCategory = remember(existing, initialType) {
        existing?.category?.takeIf { it.isNotBlank() }
            ?: CategoryPreferences.resolveDefaultCategory(
                context = context,
                prefKey = "tx_$initialType",
                availableCategories = CategoryCatalog.categoriesForType(initialType),
                transactions = uiState.periodTransactions,
                txType = initialType
            )
    }
    var amountText by rememberSaveable { mutableStateOf(initialAmountText) }
    var selectedCategory by rememberSaveable { mutableStateOf(initialCategory) }
    var userPickedCategory by rememberSaveable { mutableStateOf(isEdit) }
    var noteText by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var quickInputText by rememberSaveable { mutableStateOf("") }
    var chosenTimestamp by rememberSaveable { mutableLongStateOf(initialTimestamp) }
    var isSheetDatePickerOpen by remember { mutableStateOf(false) }

    val isDirty = !saved && (
        if (isEdit) {
            titleText != existing.title ||
                amountText != initialAmountText ||
                noteText != existing.note ||
                selectedType != initialType ||
                selectedCategory != initialCategory ||
                selectedWallet != initialFromWallet ||
                selectedToWallet != initialToWallet ||
                chosenTimestamp != initialTimestamp
        } else {
            titleText.isNotBlank() || amountText.isNotBlank() || noteText.isNotBlank()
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

    var insufficientBalanceInfo by remember { mutableStateOf<InsufficientBalanceInfo?>(null) }

    val sheetDim = animateFloatAsState(
        targetValue = if (isSheetDatePickerOpen || insufficientBalanceInfo != null) 1f else 0f,
        animationSpec = WalletzMotion.color(205),
        label = "tx_sheet_datepicker_dim"
    )

    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorTick by remember { mutableIntStateOf(0) }
    var userPickedWallet by rememberSaveable { mutableStateOf(isEdit || uiState.walletFilter != null) }

    LaunchedEffect(titleText, selectedType) {
        if (!isEdit && selectedType != CategoryCatalog.TYPE_TRANSFER && titleText.trim().length >= 2) {
            val learned = MerchantMemoryStore.lookup(context, titleText, selectedType)
            if (learned != null) {
                if (!userPickedCategory && learned.category in CategoryCatalog.categoriesForType(selectedType)) {
                    selectedCategory = learned.category
                }
                if (!userPickedWallet) {
                    val matchedPocket = activePockets.firstOrNull {
                        it.name.equals(learned.walletSource, ignoreCase = true)
                    }
                    if (matchedPocket != null) {
                        selectedWallet = matchedPocket.name
                    }
                }
            }
        }
    }

    val typeOptions = buildList {
        add(CategoryCatalog.TYPE_EXPENSE to stringResource(R.string.chip_expense))
        add(CategoryCatalog.TYPE_INCOME to stringResource(R.string.chip_income))
        if (activePockets.size >= 2 || existing?.type == CategoryCatalog.TYPE_TRANSFER) {
            add(CategoryCatalog.TYPE_TRANSFER to stringResource(R.string.label_transfer))
        }
    }
    val selectedTypeIndex = typeOptions.indexOfFirst { it.first == selectedType }.coerceAtLeast(0)
    val isTransfer = selectedType == CategoryCatalog.TYPE_TRANSFER

    val availableCategories = remember(selectedType, existing?.category, uiState.periodTransactions) {
        val base = CategoryPreferences.orderByFrequency(
            availableCategories = CategoryCatalog.categoriesForType(selectedType),
            transactions = uiState.periodTransactions,
            txType = selectedType
        )
        val exCat = existing?.category
        if (existing != null && exCat != null && existing.type == selectedType && exCat !in base) {
            listOf(exCat) + base
        } else {
            base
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
            WalletzDragHandle(dim = { sheetDim.value })
        },
        sheetModifier = sheetModifier,
        morphFromFab = !isEdit,
        headerTintColor = if (isTransfer) WalletzColors.Info else WalletzColors.categoryColor(selectedCategory)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { applySheetBackdrop(sheetDim.value) }
                .iosDragToDismissKeyboard()
                .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFlingBehavior())
                .padding(horizontal = HigSpace.Section, vertical = HigSpace.Micro),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
        ) {
            val txSaveShakeTick = rememberErrorShakeTick(null, errorTick)
            val triggerTxSave: () -> Unit = {
                if (!saved) {
                    val rawTitle = titleText.trim()
                    val resolvedTitle = when {
                        rawTitle.isNotEmpty() -> rawTitle
                        isTransfer -> context.getString(
                            R.string.default_transfer_title_fmt,
                            CategoryCatalog.displayPocketName(selectedWallet, DateSyncUtils.activeIsIndonesian),
                            CategoryCatalog.displayPocketName(selectedToWallet, DateSyncUtils.activeIsIndonesian)
                        )
                        else -> CategoryCatalog.displayCategory(selectedCategory, DateSyncUtils.activeIsIndonesian)
                    }
                    if (isTransfer && selectedWallet.equals(selectedToWallet, ignoreCase = true)) {
                        Toast.makeText(context, R.string.err_transfer_same_wallet, Toast.LENGTH_SHORT).show()
                    } else {
                        when (val parsed = CurrencyUtils.parseAmountDetailed(amountText, allowNegative = false)) {
                            is CurrencyUtils.ParseResult.Empty,
                            is CurrencyUtils.ParseResult.Invalid -> {
                                amountError = context.getString(R.string.err_amount_positive)
                                errorTick++
                            }
                            is CurrencyUtils.ParseResult.Overflow -> {
                                amountError = context.getString(R.string.err_amount_overflow)
                                errorTick++
                            }
                            is CurrencyUtils.ParseResult.Success -> {
                                if (parsed.amount <= 0L) {
                                    amountError = context.getString(R.string.err_amount_positive)
                                    errorTick++
                                } else {
                                    val note = noteText.trim()
                                    if (isTransfer) {
                                        val fromBalance = uiState.overallPocketBalances
                                            .firstOrNull {
                                                it.walletSource.equals(
                                                    CategoryCatalog.normalizeWalletSource(selectedWallet),
                                                    ignoreCase = true
                                                )
                                            }?.balance ?: 0L
                                        val availableForTransfer = BalanceCalculator.effectiveAvailableForPocket(
                                            pocketBalance = fromBalance,
                                            walletSource = selectedWallet,
                                            existingTransaction = existing
                                        )
                                        if (availableForTransfer < parsed.amount) {
                                            insufficientBalanceInfo = InsufficientBalanceInfo(
                                                itemName = resolvedTitle,
                                                requiredAmount = parsed.amount,
                                                availableBalance = availableForTransfer
                                            )
                                        } else {
                                            val crossOverdraft = findCrossPocketOverdraft(
                                                overallBalances = uiState.overallPocketBalances,
                                                existing = existing,
                                                newTx = TransactionEntity(
                                                    title = resolvedTitle,
                                                    amount = parsed.amount,
                                                    type = CategoryCatalog.TYPE_TRANSFER,
                                                    category = CategoryCatalog.CATEGORY_TRANSFER,
                                                    walletSource = selectedWallet,
                                                    timestamp = chosenTimestamp,
                                                    transferPeerWallet = selectedToWallet,
                                                    isTransferOut = true
                                                )
                                            )
                                            if (crossOverdraft != null) {
                                                insufficientBalanceInfo = crossOverdraft
                                            } else {
                                                onSaveTransfer(
                                                    existing?.transferGroupId,
                                                    if (existing != null && existing.id > 0L && existing.transferGroupId.isNullOrBlank()) existing.id else null,
                                                    resolvedTitle,
                                                    parsed.amount,
                                                    selectedWallet,
                                                    selectedToWallet,
                                                    note,
                                                    chosenTimestamp
                                                )
                                                finishSave()
                                            }
                                        }
                                    } else {
                                        var blocked = false
                                        if (selectedType == CategoryCatalog.TYPE_EXPENSE) {
                                            val pocketBalance = uiState.overallPocketBalances
                                                .firstOrNull {
                                                    it.walletSource.equals(
                                                        CategoryCatalog.normalizeWalletSource(selectedWallet),
                                                        ignoreCase = true
                                                    )
                                                }?.balance ?: 0L
                                            val availableBalance = BalanceCalculator.effectiveAvailableForPocket(
                                                pocketBalance = pocketBalance,
                                                walletSource = selectedWallet,
                                                existingTransaction = existing
                                            )
                                            if (availableBalance < parsed.amount) {
                                                val shortfall = parsed.amount - availableBalance
                                                val normSelected = CategoryCatalog.normalizeWalletSource(selectedWallet)
                                                val donor = uiState.overallPocketBalances
                                                    .filter {
                                                        !it.walletSource.equals(normSelected, ignoreCase = true) &&
                                                            it.balance >= shortfall
                                                    }
                                                    .maxByOrNull { it.balance }
                                                insufficientBalanceInfo = InsufficientBalanceInfo(
                                                    itemName = resolvedTitle,
                                                    requiredAmount = parsed.amount,
                                                    availableBalance = availableBalance,
                                                    rebalanceSourceWallet = donor?.walletSource,
                                                    rebalanceShortfall = if (donor != null) shortfall else 0L
                                                )
                                                blocked = true
                                            }
                                        }
                                        if (!blocked) {
                                            val crossOverdraft = findCrossPocketOverdraft(
                                                overallBalances = uiState.overallPocketBalances,
                                                existing = existing,
                                                newTx = TransactionEntity(
                                                    title = resolvedTitle,
                                                    amount = parsed.amount,
                                                    type = selectedType,
                                                    category = selectedCategory,
                                                    timestamp = chosenTimestamp,
                                                    walletSource = selectedWallet
                                                )
                                            )
                                            if (crossOverdraft != null) {
                                                insufficientBalanceInfo = crossOverdraft
                                            } else {
                                                val preservedNeedId = if (selectedType == CategoryCatalog.TYPE_EXPENSE) {
                                                    existing?.needId
                                                } else {
                                                    null
                                                }
                                                val safeCategory = selectedCategory.takeIf { it.isNotBlank() && it in availableCategories } ?: "Other"
                                                CategoryPreferences.saveLastUsedCategory(context, "tx_$selectedType", safeCategory)
                                                MerchantMemoryStore.learn(context, resolvedTitle, selectedType, safeCategory, selectedWallet)
                                                onSaveTransaction(
                                                    existing?.id?.takeIf { it > 0L },
                                                    existing?.transferGroupId,
                                                    resolvedTitle,
                                                    parsed.amount,
                                                    selectedType,
                                                    safeCategory,
                                                    note,
                                                    chosenTimestamp,
                                                    preservedNeedId,
                                                    selectedWallet
                                                )
                                                finishSave()
                                            }
                                        }
                                    }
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
                    text = stringResource(if (isEdit) R.string.dialog_tx_edit else R.string.dialog_tx_new),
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
                    onClick = triggerTxSave,
                    label = stringResource(R.string.btn_save),
                    accent = MaterialTheme.colorScheme.primary,
                    useBackdrop = false,
                    modifier = Modifier.walletzShake(txSaveShakeTick)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (!isEdit) {
                val parsedQuick = remember(quickInputText, activePockets, selectedWallet) {
                    NaturalTxParser.parse(
                        context = context,
                        rawInput = quickInputText,
                        activePockets = activePockets,
                        defaultWallet = selectedWallet
                    )
                }
                val applyParsedQuick: (NaturalTxParser.ParsedNaturalTx) -> Unit = { parsed ->
                    selectedType = parsed.type
                    amountText = CurrencyUtils.formatPlainNumber(parsed.amount)
                    titleText = parsed.title
                    selectedWallet = parsed.walletSource
                    selectedCategory = parsed.category
                    userPickedCategory = true
                    userPickedWallet = true
                    amountError = null
                    titleError = null
                    quickInputText = ""
                    haptics.confirm()
                }
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Micro)) {
                    MonoTextField(
                        value = quickInputText,
                        onValueChange = { quickInputText = it },
                        placeholder = stringResource(R.string.hint_quick_input)
                    )
                    AnimatedVisibility(
                        visible = parsedQuick != null,
                        enter = fadeIn(WalletzMotion.enter(170)) + expandVertically(WalletzMotion.enter(190)),
                        exit = fadeOut(WalletzMotion.exit(120)) + shrinkVertically(WalletzMotion.exit(140))
                    ) {
                        val parsed = parsedQuick ?: return@AnimatedVisibility
                        val catColor = WalletzColors.categoryColor(parsed.category)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(HigShapes.Control)
                                .background(WalletzColors.FillSubtle)
                                .border(1.dp, WalletzColors.MonoBorder, HigShapes.Control)
                                .padding(horizontal = HigSpace.Tight, vertical = HigSpace.Micro),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(HigShapes.Pill)
                                        .background(WalletzColors.MonoSurface)
                                        .padding(horizontal = HigSpace.Tight, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = CurrencyUtils.formatRupiah(parsed.amount),
                                        style = WalletzText.NumericCaption,
                                        color = if (parsed.type == CategoryCatalog.TYPE_INCOME) WalletzColors.Income else WalletzColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(HigShapes.Pill)
                                        .background(WalletzColors.Info.copy(alpha = 0.12f))
                                        .padding(horizontal = HigSpace.Tight, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = CategoryCatalog.displayPocketName(parsed.walletSource, DateSyncUtils.activeIsIndonesian),
                                        style = WalletzText.NumericCaption,
                                        color = WalletzColors.Info,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(HigShapes.Pill)
                                        .background(catColor.copy(alpha = 0.14f))
                                        .padding(horizontal = HigSpace.Tight, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = CategoryCatalog.displayCategoryShort(parsed.category, DateSyncUtils.activeIsIndonesian),
                                        style = WalletzText.NumericCaption,
                                        color = catColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(HigShapes.Pill)
                                    .background(WalletzColors.Info)
                                    .hapticClickable(haptic = HapticKind.Confirm) {
                                        applyParsedQuick(parsed)
                                    }
                                    .padding(horizontal = HigSpace.Base, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.btn_quick_apply),
                                    style = WalletzText.NumericCaption,
                                    color = WalletzColors.MonoSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            MonoSegmentedTabs(
                options = typeOptions.map { it.second },
                selectedIndex = selectedTypeIndex,
                height = 44.dp,
                pill = true,
                softThumb = true,
                onSelect = { idx ->
                    val nextType = typeOptions[idx].first
                    if (nextType != selectedType) {
                        selectedType = nextType
                        if (nextType == CategoryCatalog.TYPE_TRANSFER) {
                            if (selectedToWallet.equals(selectedWallet, ignoreCase = true)) {
                                selectedToWallet = defaultOtherWallet(selectedWallet, activePockets)
                            }
                        } else {
                            selectedCategory = CategoryPreferences.resolveDefaultCategory(
                                context = context,
                                prefKey = "tx_$nextType",
                                availableCategories = CategoryCatalog.categoriesForType(nextType),
                                transactions = uiState.periodTransactions,
                                txType = nextType
                            )
                            userPickedCategory = false
                        }
                    }
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                MonoHeroAmountField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        if (amountError != null) amountError = null
                    },
                    errorText = amountError,
                    shakeTrigger = errorTick,
                    autoFocus = initialIsAdd
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val presetScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(presetScroll),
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
                                        val current = CurrencyUtils.parseAmount(amountText, allowNegative = false)
                                        val next = (current + delta).coerceAtMost(1_000_000_000_000_000L)
                                        haptics.selection()
                                        amountText = CurrencyUtils.formatPlainNumber(next)
                                        amountError = null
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
                        val (resetPillInteraction, resetPillScale) = rememberPressScale(scaleDown = 0.92f)
                        Box(
                            modifier = Modifier
                                .heightIn(min = HigSize.MinTouch)
                                .hapticClickable(
                                    interactionSource = resetPillInteraction,
                                    indication = null
                                ) {
                                    amountText = ""
                                    amountError = null
                                }
                                .padding(horizontal = HigSpace.Tight),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.btn_reset),
                                style = WalletzText.NumericCaption,
                                color = WalletzColors.MonoTextMuted,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = resetPillScale.value
                                    scaleY = resetPillScale.value
                                }
                            )
                        }
                    }
                }
            }

            MonoTextField(
                value = titleText,
                onValueChange = {
                    titleText = it
                    if (titleError != null) titleError = null
                },
                placeholder = stringResource(
                    if (isTransfer) R.string.hint_transfer_title else R.string.hint_tx_title
                ),
                errorText = titleError,
                shakeTrigger = errorTick
            )

            val suggestedCategory = remember(titleText, selectedType, selectedCategory, isTransfer, availableCategories) {
                if (isTransfer || !selectedCategory.equals("Other", ignoreCase = true)) {
                    null
                } else {
                    (MerchantMemoryStore.lookup(context, titleText, selectedType)?.category
                        ?: CategoryCatalog.suggestCategoryForTitle(titleText, selectedType))
                        ?.takeIf { it != "Other" && it in availableCategories }
                }
            }
            AnimatedVisibility(
                visible = suggestedCategory != null,
                enter = fadeIn(WalletzMotion.enter(180)) + expandVertically(WalletzMotion.enter(200)),
                exit = fadeOut(WalletzMotion.exit(130)) + shrinkVertically(WalletzMotion.exit(145))
            ) {
                val targetCat = suggestedCategory ?: return@AnimatedVisibility
                val (suggInteraction, suggScale) = rememberPressScale(scaleDown = 0.94f)
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = suggScale.value
                            scaleY = suggScale.value
                        }
                        .clip(HigShapes.Pill)
                        .background(WalletzColors.categoryColor(targetCat).copy(alpha = 0.14f))
                        .border(1.dp, WalletzColors.categoryColor(targetCat).copy(alpha = 0.45f), HigShapes.Pill)
                        .hapticClickable(
                            interactionSource = suggInteraction,
                            indication = null,
                            haptic = HapticKind.Tick
                        ) {
                            selectedCategory = targetCat
                            userPickedCategory = true
                        }
                        .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
                ) {
                    Icon(
                        painter = painterResource(id = categoryIconRes(targetCat)),
                        contentDescription = null,
                        tint = WalletzColors.categoryColor(targetCat),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.cat_suggestion_fmt,
                            CategoryCatalog.displayCategory(targetCat, DateSyncUtils.activeIsIndonesian)
                        ),
                        style = WalletzText.ChipSelected,
                        color = WalletzColors.TextPrimary
                    )
                }
            }

            if (activePockets.size > 1 || isTransfer) {
                MonoWalletSelector(
                    label = stringResource(
                        if (isTransfer) R.string.label_wallet_from else R.string.label_wallet_source
                    ),
                    selectedWallet = selectedWallet,
                    pockets = activePockets,
                    onSelect = { w ->
                        selectedWallet = w
                        if (isTransfer && selectedToWallet.equals(w, ignoreCase = true)) {
                            selectedToWallet = defaultOtherWallet(w, activePockets)
                        }
                    }
                )
            }

            AnimatedContent(
                targetState = isTransfer,
                transitionSpec = {
                    (fadeIn(WalletzMotion.enter(200)) + expandVertically(WalletzMotion.enter(225)))
                        .togetherWith(fadeOut(WalletzMotion.exit(145)) + shrinkVertically(WalletzMotion.exit(160)))
                },
                label = "tx_transfer_or_category"
            ) { transferMode ->
                if (transferMode) {
                    MonoWalletSelector(
                        label = stringResource(R.string.label_wallet_to),
                        selectedWallet = selectedToWallet,
                        pockets = activePockets,
                        onSelect = { selectedToWallet = it }
                    )
                } else {
                    MonoCategoryChipRow(
                        label = stringResource(R.string.label_category),
                        categories = availableCategories,
                        selectedCategory = selectedCategory,
                        onSelect = {
                            selectedCategory = it
                            userPickedCategory = true
                        },
                        topCount = 2,
                        horizontalBleed = HigSpace.Section,
                        labelForCategory = { CategoryCatalog.displayCategoryShort(it, DateSyncUtils.activeIsIndonesian) }
                    )
                }
            }

            val (dateRowInteraction, dateRowScale) = rememberPressScale(scaleDown = 0.98f)
            val todayLabel = stringResource(R.string.group_today)
            val yesterdayLabel = stringResource(R.string.group_yesterday)
            val compactDateText = remember(chosenTimestamp, todayLabel, yesterdayLabel, DateSyncUtils.activeIsIndonesian) {
                val chosenCal = Calendar.getInstance().apply { timeInMillis = chosenTimestamp }
                val nowCal = Calendar.getInstance()
                val yestCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                when {
                    chosenCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                        chosenCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) ->
                        "$todayLabel, ${DateSyncUtils.formatTimeOnly(chosenTimestamp)}"
                    chosenCal.get(Calendar.YEAR) == yestCal.get(Calendar.YEAR) &&
                        chosenCal.get(Calendar.DAY_OF_YEAR) == yestCal.get(Calendar.DAY_OF_YEAR) ->
                        "$yesterdayLabel, ${DateSyncUtils.formatTimeOnly(chosenTimestamp)}"
                    else -> DateSyncUtils.formatCompactTransactionDate(chosenTimestamp)
                }
            }
            var showNoteField by rememberSaveable { mutableStateOf(noteText.isNotBlank()) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = HigSize.ControlVisual)
                        .graphicsLayer {
                            scaleX = dateRowScale.value
                            scaleY = dateRowScale.value
                        }
                        .clip(HigShapes.Control)
                        .background(WalletzColors.FillSubtle)
                        .pressOverlay(dateRowInteraction)
                        .border(1.dp, WalletzColors.FillMuted, HigShapes.Control)
                        .hapticClickable(
                            interactionSource = dateRowInteraction,
                            indication = null
                        ) {
                            isSheetDatePickerOpen = true
                        }
                        .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar),
                        contentDescription = null,
                        tint = WalletzColors.MonoTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(HigSpace.Tight))
                    Text(
                        text = compactDateText,
                        style = WalletzText.BodyCompact,
                        color = WalletzColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!showNoteField) {
                    val (noteBtnInteraction, noteBtnScale) = rememberPressScale(scaleDown = 0.96f)
                    Row(
                        modifier = Modifier
                            .heightIn(min = HigSize.ControlVisual)
                            .graphicsLayer {
                                scaleX = noteBtnScale.value
                                scaleY = noteBtnScale.value
                            }
                            .clip(HigShapes.Control)
                            .background(WalletzColors.FillSubtle)
                            .pressOverlay(noteBtnInteraction)
                            .border(1.dp, WalletzColors.FillMuted, HigShapes.Control)
                            .hapticClickable(
                                interactionSource = noteBtnInteraction,
                                indication = null
                            ) { showNoteField = true }
                            .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "+ ${stringResource(R.string.btn_add_note)}",
                            style = WalletzText.BodyCompact,
                            color = WalletzColors.MonoTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showNoteField) {
                MonoTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = stringResource(R.string.hint_note_optional)
                )
            }

            if (isEdit && onDelete != null) {
                HigContentCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = HigShapes.Control,
                    onClick = { if (!saved) onDelete() },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = HigSpace.Base)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = weightedIconRes(R.drawable.ic_delete, androidx.compose.ui.text.font.FontWeight.SemiBold)),
                            contentDescription = null,
                            tint = WalletzColors.Danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(HigSpace.Tight))
                        Text(
                            text = stringResource(R.string.btn_delete_confirm),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.Danger
                        )
                    }
                }
            }
            IosKeyboardAccessoryBar(
                onAddDelta = { delta ->
                    val current = CurrencyUtils.parseAmount(amountText, allowNegative = false)
                    val next = (current + delta).coerceAtMost(1_000_000_000_000_000L)
                    amountText = CurrencyUtils.formatPlainNumber(next)
                    amountError = null
                },
                onAppendTripleZero = {
                    val current = CurrencyUtils.parseAmount(amountText, allowNegative = false)
                    val next = (if (current == 0L) 1_000L else current * 1_000L).coerceAtMost(1_000_000_000_000_000L)
                    amountText = CurrencyUtils.formatPlainNumber(next)
                    amountError = null
                },
                onDone = triggerTxSave
            )
            Spacer(modifier = Modifier.height(HigSpace.Micro))
        }
    }

    if (isSheetDatePickerOpen) {
        WalletzDateTimePickerDialog(
            initialMillis = chosenTimestamp,
            includeTime = true,
            onDismiss = { isSheetDatePickerOpen = false },
            onConfirm = { newMillis ->
                chosenTimestamp = newMillis
                isSheetDatePickerOpen = false
            }
        )
    }

    if (guard.isDiscardPromptVisible) {
        DiscardChangesDialog(onKeepEditing = guard::keepEditing, onDiscard = closeSheet)
    }

    insufficientBalanceInfo?.let { info ->
        val donorWallet = info.rebalanceSourceWallet
        val shortfall = info.rebalanceShortfall
        InsufficientBalanceDialog(
            itemName = info.itemName,
            requiredAmount = info.requiredAmount,
            availableBalance = info.availableBalance,
            isNeed = false,
            isCrossPocket = info.isCrossPocket,
            rebalanceSourceWallet = donorWallet,
            rebalanceAmount = shortfall,
            onRebalanceAndContinue = if (donorWallet != null && shortfall > 0L && !info.isCrossPocket) {
                {
                    val rebalanceTitle = context.getString(
                        R.string.default_rebalance_title_fmt,
                        CategoryCatalog.displayPocketName(donorWallet, DateSyncUtils.activeIsIndonesian),
                        CategoryCatalog.displayPocketName(selectedWallet, DateSyncUtils.activeIsIndonesian)
                    )
                    val safeCategory = selectedCategory.takeIf { it.isNotBlank() && it in availableCategories } ?: "Other"
                    val note = noteText.trim()
                    val preservedNeedId = if (selectedType == CategoryCatalog.TYPE_EXPENSE) existing?.needId else null
                    onSaveTransfer(
                        null,
                        null,
                        rebalanceTitle,
                        shortfall,
                        donorWallet,
                        selectedWallet,
                        "",
                        (chosenTimestamp - 1_000L).coerceAtLeast(1L)
                    )
                    CategoryPreferences.saveLastUsedCategory(context, "tx_$selectedType", safeCategory)
                    MerchantMemoryStore.learn(context, info.itemName, selectedType, safeCategory, selectedWallet)
                    onSaveTransaction(
                        existing?.id?.takeIf { it > 0L },
                        existing?.transferGroupId,
                        info.itemName,
                        info.requiredAmount,
                        selectedType,
                        safeCategory,
                        note,
                        chosenTimestamp,
                        preservedNeedId,
                        selectedWallet
                    )
                    insufficientBalanceInfo = null
                    finishSave()
                }
            } else {
                null
            },
            onDismiss = { insufficientBalanceInfo = null }
        )
    }
}
