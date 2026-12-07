package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.ui.WalletzUiState
import com.walletz.app.ui.hig.GlassButton
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.ui.compose.HapticKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ManagePocketsSheet(
    visible: Boolean = true,
    uiState: WalletzUiState,
    isBalanceHidden: Boolean,
    onDismiss: () -> Unit,
    onAddPocket: (name: String, iconKey: String, colorHex: String) -> Unit,
    onEditPocket: (id: Long, newName: String, iconKey: String, colorHex: String) -> Unit,
    onMovePocket: (id: Long, moveUp: Boolean) -> Unit,
    onDeletePocket: (id: Long) -> Unit,
    onLockedPocketTap: () -> Unit
) {
    // Pocket implisit (id 0, sesaat sebelum Cash terkunci dipastikan ada di DB) bukan pocket nyata: jangan ditampilkan.
    val activePockets = uiState.pockets.filter { it.id != 0L }
    val balanceByLower = remember(uiState.pocketBalances) {
        uiState.pocketBalances.associate { it.walletSource.lowercase() to it.balance }
    }
    // Pakai hitungan seumur hidup (bukan periodTransactions): menghapus pocket memindahkan SEMUA
    // transaksinya, jadi dialog konfirmasi tidak boleh bergantung pada filter periode aktif.
    val txCountByLower = uiState.pocketTransactionCounts
    val maskedBalanceText = stringResource(R.string.masked_balance)

    var showFormSheet by remember { mutableStateOf(false) }
    var editingPocket by remember { mutableStateOf<PocketEntity?>(null) }
    var deletingPocket by remember { mutableStateOf<PocketEntity?>(null) }
    var pocketDeleteConfirmed by remember { mutableStateOf(false) }
    val pocketHaptics = rememberWalletzHaptics()
    // Pocket yang baru ditambah disorot sebentar (tidak pada daftar awal saat sheet dibuka).
    val newPocketIds = rememberNewItemIds(ids = activePockets.map { it.id })
    // Animasi muncul bertahap hanya untuk saat sheet baru dibuka; setelah itu baris biasa
    // (supaya baris yang di-scroll masuk lagi tidak memutar ulang animasi).
    var entranceDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WalletzMotion.ms(700).toLong())
        entranceDone = true
    }

    WalletzModalBottomSheet(
        visible = visible,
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.dialog_manage_pockets_title),
                    style = WalletzText.Title,
                    color = WalletzColors.TextPrimary
                )
                Text(
                    text = "${activePockets.size}",
                    style = WalletzText.NumericCaption,
                    color = WalletzColors.MonoTextMuted
                )
            }

            Text(
                text = stringResource(R.string.manage_pockets_subtitle),
                style = WalletzText.BodyCompact,
                color = WalletzColors.MonoTextSecondary
            )
            Text(
                text = stringResource(R.string.manage_pockets_cash_locked_note),
                style = WalletzText.BodyCompact,
                color = WalletzColors.MonoTextMuted
            )

            // Selama semua baris muat, daftar tidak perlu bisa di-scroll. Tanpa ini LazyColumn ikut
            // berebut gestur vertikal dengan sheet, sehingga tap yang sedikit bergeser di tombol
            // aksi bisa tertelan sebagai drag dan tombol tidak bereaksi.
            val pocketListState = rememberLazyListState()
            LazyColumn(
                state = pocketListState,
                flingBehavior = rememberIosFlingBehavior(),
                userScrollEnabled = pocketListState.canScrollForward || pocketListState.canScrollBackward,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
            ) {
                itemsIndexed(
                    items = activePockets,
                    key = { _, item -> item.id }
                ) { index, pocket ->
                    val bal = balanceByLower[pocket.name.lowercase()] ?: 0L
                    // Cash/Tunai terkunci: tidak bisa diedit/di-rename maupun dihapus.
                    val isLocked = CategoryCatalog.isCashPocket(pocket)
                    // Cash juga tidak boleh digeser, dan pocket lain tidak boleh menimpa posisi 0 selagi Cash
                    // di sana (sama dengan guard di WalletzDao.movePocketOrderAtomic).
                    val cashAtTop = activePockets.firstOrNull()?.let { CategoryCatalog.isCashPocket(it) } == true
                    val canMoveUp = index > 0 && !isLocked && !(cashAtTop && index == 1)
                    val canMoveDown = index < activePockets.lastIndex && !isLocked
                    val canEdit = !isLocked
                    val canDelete = !isLocked && activePockets.size > 1
                    // Naik tiap kali tombol terkunci disentuh -> gembok bergoyang + baris bergetar.
                    var lockShake by remember(pocket.id) { mutableIntStateOf(0) }
                    val onLockedTap = {
                        lockShake++
                        pocketHaptics.reject()
                        onLockedPocketTap()
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = WalletzMotion.enter(),
                                placementSpec = WalletzMotion.glide(),
                                fadeOutSpec = WalletzMotion.exit()
                            )
                            .let { if (!entranceDone) it.cascadeIn(index) else it }
                            .walletzShake(lockShake, amplitude = 4.dp)
                            .walletzNewFlash(
                                active = pocket.id in newPocketIds,
                                shape = HigShapes.Control
                            )
                            .clip(HigShapes.Control)
                            .background(WalletzColors.FillSubtle)
                            .border(1.dp, WalletzColors.Separator, HigShapes.Control)
                            .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(WalletzColors.MonoSurfaceGlow)
                                .border(1.dp, WalletzColors.MonoBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = pocketIconResByKey(pocket.iconKey)),
                                contentDescription = pocket.name,
                                tint = WalletzColors.pocketColor(pocket),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(HigSpace.Base))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = CategoryCatalog.displayPocketName(pocket.name, DateSyncUtils.activeIsIndonesian),
                                    style = WalletzText.ItemTitleCompact,
                                    color = WalletzColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isLocked) {
                                    Spacer(modifier = Modifier.width(HigSpace.Micro))
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_lock),
                                        contentDescription = stringResource(R.string.cd_pocket_locked),
                                        tint = WalletzColors.MonoTextMuted,
                                        modifier = Modifier
                                            .size(12.dp)
                                            .walletzWiggle(lockShake)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isBalanceHidden) maskedBalanceText else CurrencyUtils.formatRupiah(bal),
                                style = WalletzText.NumericCaption,
                                color = WalletzColors.MonoTextSecondary
                            )
                        }

                        // Tombol berdampingan tanpa Spacer: jarak visual sudah dari area sentuh 36dp vs lingkaran 32dp.
                        PocketActionCircleButton(
                            iconRes = R.drawable.ic_arrow_up,
                            contentDesc = stringResource(R.string.cd_move_up),
                            enabled = canMoveUp,
                            onClick = { onMovePocket(pocket.id, true) }
                        )
                        PocketActionCircleButton(
                            iconRes = R.drawable.ic_arrow_down,
                            contentDesc = stringResource(R.string.cd_move_down),
                            enabled = canMoveDown,
                            onClick = { onMovePocket(pocket.id, false) }
                        )
                        PocketActionCircleButton(
                            iconRes = R.drawable.ic_edit,
                            contentDesc = stringResource(R.string.cd_edit_pocket),
                            enabled = canEdit,
                            onDisabledClick = if (isLocked) onLockedTap else null,
                            onClick = {
                                editingPocket = pocket
                                showFormSheet = true
                            }
                        )
                        PocketActionCircleButton(
                            iconRes = R.drawable.ic_delete,
                            contentDesc = stringResource(R.string.cd_delete_pocket),
                            enabled = canDelete,
                            tint = if (canDelete) WalletzColors.Danger else WalletzColors.MonoTextMuted,
                            onDisabledClick = if (isLocked) onLockedTap else null,
                            onClick = {
                                pocketDeleteConfirmed = false
                                deletingPocket = pocket
                            }
                        )
                    }
                }
            }

            val (addInteraction, addScale) = rememberPressScale(scaleDown = 0.97f)
            val (closeInteraction, closeScale) = rememberPressScale(scaleDown = 0.97f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HigSpace.Micro, bottom = HigSpace.Base),
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Base)
            ) {
                GlassButton(
                    text = stringResource(R.string.btn_close),
                    onClick = onDismiss,
                    backdrop = currentWalletzBackdrop(),
                    useBackdrop = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = stringResource(R.string.btn_add_pocket),
                    onClick = {
                        editingPocket = null
                        showFormSheet = true
                    },
                    backdrop = currentWalletzBackdrop(),
                    prominent = true,
                    useBackdrop = false,
                    modifier = Modifier.weight(1.35f)
                )
            }
        }
    }

    if (showFormSheet) {
        PocketFormSheet(
            existing = editingPocket,
            existingPockets = activePockets,
            onDismiss = {
                showFormSheet = false
                editingPocket = null
            },
            onSave = { name, iconKey, colorHex ->
                val target = editingPocket
                if (target == null) {
                    onAddPocket(name, iconKey, colorHex)
                } else {
                    onEditPocket(target.id, name, iconKey, colorHex)
                }
            }
        )
    }

    deletingPocket?.let { target ->
        val isIdDisplay = DateSyncUtils.activeIsIndonesian
        // Pocket cadangan untuk pesan konfirmasi hapus: utamakan Cash/Tunai (terkunci, selalu ada),
        // lalu pocket aktif pertama yang bukan target.
        val fallbackPocket = activePockets.firstOrNull { CategoryCatalog.isCashPocket(it) }
            ?: activePockets.firstOrNull { it.id != target.id }
        val targetDisplay = CategoryCatalog.displayPocketName(target.name, isIdDisplay)
        val fallbackDisplay = fallbackPocket?.let { CategoryCatalog.displayPocketName(it.name, isIdDisplay) }.orEmpty()
        val txCount = txCountByLower[target.name.lowercase()] ?: 0
        val message = if (fallbackPocket != null && txCount > 0) {
            stringResource(R.string.confirm_delete_pocket_msg_fmt, targetDisplay, fallbackDisplay)
        } else {
            stringResource(R.string.confirm_delete_pocket_empty_msg_fmt, targetDisplay)
        }
        WalletzDeleteDialog(
            title = stringResource(R.string.confirm_delete_pocket_title),
            message = message,
            onDismiss = {
                deletingPocket = null
                pocketDeleteConfirmed = false
            },
            onConfirm = {
                // Penutupan dialog diurus surface (animasi keluar, lalu onDismiss di atas).
                // Flag ini mencegah LaunchedEffect di bawah mencabut dialog seketika saat pocket
                // sudah hilang dari daftar, supaya animasi keluarnya tetap terlihat.
                pocketDeleteConfirmed = true
                onDeletePocket(target.id)
            }
        )
    }

    // Pocket yang sedang menunggu konfirmasi bisa hilang dari daftar (mis. sudah terhapus): tutup dialognya.
    LaunchedEffect(uiState.pockets) {
        val pending = deletingPocket ?: return@LaunchedEffect
        if (!pocketDeleteConfirmed && uiState.pockets.none { it.id == pending.id }) deletingPocket = null
    }
}

@Composable
private fun PocketActionCircleButton(
    iconRes: Int,
    contentDesc: String,
    enabled: Boolean,
    tint: Color = WalletzColors.MonoTextSecondary,
    // Dipanggil saat tombol yang tampil redup (enabled = false) diketuk, mis. pocket Cash terkunci.
    onDisabledClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val (interaction, scale) = rememberPressScale(scaleDown = 0.88f, enabled = enabled)
    // Area sentuh (PocketActionHitSize) sengaja lebih besar dari lingkaran yang terlihat dan TIDAK
    // ikut mengecil/membesar. Dulu efek tekan (scale) dipasang di node yang sama dengan clickable,
    // jadi saat jari menekan, area sentuhnya ikut menyusut dan menjauh dari jari: tap di tepi
    // tombol 30dp dibatalkan (tombol seperti "nyangkut" dan aksinya tidak jalan). Sekarang hanya
    // lingkaran visual di dalamnya yang beranimasi.
    Box(
        modifier = Modifier
            .size(PocketActionHitSize)
            .hapticClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled || onDisabledClick != null,
                role = Role.Button,
                // Saat redup, pemanggil memberi umpan baliknya sendiri (haptic reject + goyang).
                haptic = if (enabled) HapticKind.Tick else HapticKind.None,
                onClick = if (enabled) onClick else (onDisabledClick ?: {})
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(PocketActionVisualSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = if (enabled) 1f else 0.50f
                }
                .clip(CircleShape)
                .background(WalletzColors.MonoSurfaceGlow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = contentDesc,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Area sentuh tombol aksi pocket. Berdampingan tanpa jarak; jarak visual dari selisih ke lingkaran. */
private val PocketActionHitSize = 42.dp

/** Diameter lingkaran yang terlihat di dalam [PocketActionHitSize] (sisa 2dp kiri-kanan jadi jarak antar tombol). */
private val PocketActionVisualSize = 30.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PocketFormSheet(
    existing: PocketEntity?,
    existingPockets: List<PocketEntity>,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorHex: String) -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberWalletzHaptics()
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(false) }
    val isEdit = existing != null && existing.id > 0L

    var nameText by remember { mutableStateOf(existing?.name ?: "") }
    var selectedIconKey by remember { mutableStateOf(existing?.iconKey ?: CategoryCatalog.ICON_CARD) }
    var selectedColorHex by remember { mutableStateOf(existing?.colorHex ?: CategoryCatalog.POCKET_COLOR_HEXES.first()) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var errorTick by remember { mutableIntStateOf(0) }

    val availablePresets = remember(existingPockets) {
        val usedLower = existingPockets.map { it.name.lowercase() }.toSet()
        CategoryCatalog.ALL_POCKET_PRESETS.filter { it.name.lowercase() !in usedLower }
    }

    val isDirty = !saved && (
        if (isEdit) {
            nameText != existing.name ||
                selectedIconKey != existing.iconKey ||
                selectedColorHex != existing.colorHex
        } else {
            nameText.isNotBlank()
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
        onDismissRequest = {
            if (isDirty && !guard.isBypassed) guard.requestDiscard() else onDismiss()
        },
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
                .imePadding()
                .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFlingBehavior())
                .padding(horizontal = HigSpace.Section, vertical = HigSpace.Tight),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Card)
        ) {
            Text(
                text = stringResource(if (isEdit) R.string.dialog_pocket_edit else R.string.dialog_pocket_new),
                style = WalletzText.Title,
                color = WalletzColors.TextPrimary
            )

            if (!isEdit && availablePresets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                    Text(
                        text = stringResource(R.string.label_pocket_presets),
                        style = WalletzText.SectionLabel
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                    ) {
                        availablePresets.forEach { preset ->
                            val (presetInteraction, presetScale) = rememberPressScale(scaleDown = 0.94f)
                            Row(
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = presetScale.value
                                        scaleY = presetScale.value
                                    }
                                    .clip(HigShapes.Pill)
                                    .background(WalletzColors.FillSubtle)
                                    .border(1.dp, WalletzColors.FillMuted, HigShapes.Pill)
                                    .hapticClickable(
                                        interactionSource = presetInteraction,
                                        indication = null,
                                        haptic = HapticKind.Tick
                                    ) {
                                        nameText = preset.name
                                        selectedIconKey = preset.iconKey
                                        selectedColorHex = preset.colorHex
                                        nameError = null
                                    }
                                    .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = pocketIconResByKey(preset.iconKey)),
                                    contentDescription = preset.name,
                                    tint = WalletzColors.parseHexColor(preset.colorHex),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(HigSpace.Micro))
                                Text(
                                    text = preset.name,
                                    style = WalletzText.Chip,
                                    color = WalletzColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            MonoTextField(
                value = nameText,
                onValueChange = {
                    nameText = CategoryCatalog.takeSafe(it, CategoryCatalog.MAX_POCKET_NAME_LENGTH)
                    if (nameError != null) nameError = null
                },
                placeholder = stringResource(R.string.hint_pocket_name),
                errorText = nameError,
                shakeTrigger = errorTick,
                requestFocus = !isEdit
            )

            // Icon Picker
            Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                Text(
                    text = stringResource(R.string.label_pocket_icon),
                    style = WalletzText.SectionLabel
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                ) {
                    val activeTint = WalletzColors.parseHexColor(selectedColorHex)
                    CategoryCatalog.POCKET_ICON_KEYS.forEach { iconKey ->
                        val isSelected = selectedIconKey.equals(iconKey, ignoreCase = true)
                        val (iconInteraction, iconScale) = rememberPressScale(scaleDown = 0.90f)
                        val borderColor by animateColorAsState(
                            targetValue = if (isSelected) WalletzColors.TextPrimary else WalletzColors.MonoBorder,
                            animationSpec = WalletzMotion.color(),
                            label = "icon_pick_border"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .graphicsLayer {
                                    scaleX = iconScale.value
                                    scaleY = iconScale.value
                                }
                                .clip(HigShapes.Control)
                                .background(
                                    if (isSelected) WalletzColors.MonoSurfaceGlow
                                    else WalletzColors.FillSubtle
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = borderColor,
                                    shape = HigShapes.Control
                                )
                                .hapticClickable(
                                    interactionSource = iconInteraction,
                                    indication = null,
                                    haptic = HapticKind.Tick
                                ) {
                                    selectedIconKey = iconKey
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = pocketIconResByKey(iconKey)),
                                contentDescription = iconKey,
                                tint = if (isSelected) activeTint else WalletzColors.MonoTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Color Picker
            Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                Text(
                    text = stringResource(R.string.label_pocket_color),
                    style = WalletzText.SectionLabel
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                ) {
                    CategoryCatalog.POCKET_COLOR_HEXES.forEach { hex ->
                        val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                        val (colorInteraction, colorScale) = rememberPressScale(scaleDown = 0.88f)
                        val swatchColor = WalletzColors.parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .graphicsLayer {
                                    scaleX = colorScale.value
                                    scaleY = colorScale.value
                                }
                                .clip(HigShapes.Control)
                                .background(WalletzColors.FillSubtle)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) WalletzColors.TextPrimary else WalletzColors.MonoBorder,
                                    shape = HigShapes.Control
                                )
                                .hapticClickable(
                                    interactionSource = colorInteraction,
                                    indication = null,
                                    haptic = HapticKind.Tick
                                ) {
                                    selectedColorHex = hex
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                            )
                        }
                    }
                }
            }

            val (cancelInteraction, cancelScale) = rememberPressScale(scaleDown = 0.97f)
            val (saveInteraction, saveScale) = rememberPressScale(scaleDown = 0.97f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HigSpace.Micro, bottom = HigSpace.Base),
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Base)
            ) {
                GlassButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = { if (!saved) closeSheet() },
                    backdrop = currentWalletzBackdrop(),
                    useBackdrop = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = stringResource(R.string.btn_save),
                    onClick = {
                        if (saved) return@GlassButton
                        val trimmed = CategoryCatalog.canonicalPocketName(nameText)
                        if (trimmed.isEmpty()) {
                            nameError = context.getString(R.string.err_name_required)
                            errorTick++
                            return@GlassButton
                        }
                        val duplicate = existingPockets.any {
                            it.id != (existing?.id ?: -1L) && it.name.trim().equals(trimmed, ignoreCase = true)
                        }
                        if (duplicate) {
                            nameError = context.getString(R.string.err_pocket_duplicate)
                            errorTick++
                            return@GlassButton
                        }
                        onSave(trimmed, selectedIconKey, selectedColorHex)
                        finishSave()
                    },
                    backdrop = currentWalletzBackdrop(),
                    prominent = true,
                    useBackdrop = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (guard.isDiscardPromptVisible) {
        DiscardChangesDialog(onKeepEditing = guard::keepEditing, onDiscard = closeSheet)
    }
}
