package com.walletz.app.ui.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.hig.GlassDialog
import com.walletz.app.ui.hig.GlassLens
import com.walletz.app.ui.hig.GlassPill
import com.walletz.app.ui.hig.GlassSurface
import com.walletz.app.ui.hig.HigChevron
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.hig.HigRadius
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.HigType
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.BalanceCalculator
import com.walletz.app.util.CsvBackupUtils
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.DocxReportGenerator
import com.walletz.app.ui.compose.WalletzHaptics
import com.walletz.app.util.PocketBalance
import java.util.Calendar

internal fun defaultOtherWallet(source: String, pockets: List<PocketEntity>): String {
    val normSource = CategoryCatalog.normalizeWalletSource(source)
    val other = pockets.firstOrNull { !it.name.equals(normSource, ignoreCase = true) }?.name
    if (other != null) return other
    return when (normSource) {
        CategoryCatalog.WALLET_TUNAI -> CategoryCatalog.WALLET_SHOPEEPAY
        else -> CategoryCatalog.WALLET_TUNAI
    }
}

internal data class InsufficientBalanceInfo(
    val itemName: String,
    val requiredAmount: Long,
    val availableBalance: Long,
    val isCrossPocket: Boolean = false,
    val rebalanceSourceWallet: String? = null,
    val rebalanceShortfall: Long = 0L
)

/** Kontribusi satu baris transaksi ke saldo [wallet] (selaras dengan BalanceCalculator.calculateSummary). */
private fun transactionBalanceContribution(tx: TransactionEntity, wallet: String): Long {
    val target = CategoryCatalog.normalizeWalletSource(wallet)
    val main = CategoryCatalog.normalizeWalletSource(tx.walletSource)
    if (!main.equals(target, ignoreCase = true)) return 0L
    return when (tx.type) {
        CategoryCatalog.TYPE_INCOME -> tx.amount
        CategoryCatalog.TYPE_TRANSFER -> if (tx.isTransferOut) -tx.amount else tx.amount
        else -> -tx.amount
    }
}

/**
 * Simulasi dampak [existing] -> [newTx] terhadap saldo seumur hidup tiap pocket yang terlibat,
 * supaya sheet tidak ditutup sebelum ViewModel menolak perubahan karena pocket lain jadi defisit
 * (mis. edit pemasukan atau transfer yang membuat pocket tujuan lama minus).
 */
internal fun findCrossPocketOverdraft(
    overallBalances: List<PocketBalance>,
    existing: TransactionEntity?,
    newTx: TransactionEntity
): InsufficientBalanceInfo? {
    if (overallBalances.isEmpty()) return null
    val balanceByLower = overallBalances.associate { it.walletSource.lowercase() to it.balance }

    fun legs(tx: TransactionEntity): List<TransactionEntity> {
        val peer = tx.transferPeerWallet
        if (tx.type == CategoryCatalog.TYPE_TRANSFER && !peer.isNullOrBlank()) {
            return listOf(
                tx,
                tx.copy(
                    walletSource = peer,
                    transferPeerWallet = tx.walletSource,
                    isTransferOut = !tx.isTransferOut
                )
            )
        }
        return listOf(tx)
    }

    val removed = existing?.let { legs(it) }.orEmpty()
    val added = legs(newTx)
    val wallets = (removed + added)
        .map { CategoryCatalog.normalizeWalletSource(it.walletSource) }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }

    for (wallet in wallets) {
        val before = balanceByLower[wallet.lowercase()] ?: 0L
        val removedContribution = removed.sumOf { transactionBalanceContribution(it, wallet) }
        val addedContribution = added.sumOf { transactionBalanceContribution(it, wallet) }
        val after = before - removedContribution + addedContribution
        if (after < 0L && after < before) {
            return InsufficientBalanceInfo(
                itemName = newTx.title,
                requiredAmount = before - after,
                availableBalance = before,
                isCrossPocket = true
            )
        }
    }
    return null
}

@Stable
internal class WalletzSheetGuard(
    private val bypass: MutableState<Boolean>,
    private val discardPrompt: MutableState<Boolean>
) {
    val isDiscardPromptVisible: Boolean get() = discardPrompt.value
    val isBypassed: Boolean get() = bypass.value

    fun keepEditing() {
        discardPrompt.value = false
    }

    fun requestDiscard() {
        discardPrompt.value = true
    }

    fun allowHide() {
        bypass.value = true
    }

    fun hideAndDismiss(onDismiss: () -> Unit) {
        discardPrompt.value = false
        bypass.value = true
        onDismiss()
    }
}

@Composable
internal fun rememberWalletzSheetGuard(isDirty: Boolean): WalletzSheetGuard {
    val bypass = remember { mutableStateOf(false) }
    val discardPrompt = remember { mutableStateOf(false) }
    return remember { WalletzSheetGuard(bypass, discardPrompt) }
}

@Composable
internal fun IosAlertButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = WalletzColors.TextPrimary,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .pressOverlay(interactionSource)
            .hapticClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = HigSpace.Base, vertical = HigSpace.Base),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = HigType.Body.copy(fontWeight = fontWeight),
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun IosAlertSingleButton(
    text: String,
    onClick: () -> Unit,
    fontWeight: FontWeight = FontWeight.SemiBold,
    color: Color = WalletzColors.Info
) {
    HorizontalDivider(thickness = 0.5.dp, color = WalletzColors.Separator)
    IosAlertButton(
        text = text,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        fontWeight = fontWeight,
        color = color
    )
}

@Composable
internal fun IosAlertButtonPair(
    cancelText: String,
    onCancel: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    isDestructive: Boolean = false,
    confirmEnabled: Boolean = true
) {
    HorizontalDivider(thickness = 0.5.dp, color = WalletzColors.Separator)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosAlertButton(
            text = cancelText,
            onClick = onCancel,
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Normal,
            color = WalletzColors.Info
        )
        VerticalDivider(
            modifier = Modifier.fillMaxHeight(),
            thickness = 0.5.dp,
            color = WalletzColors.Separator
        )
        IosAlertButton(
            text = confirmText,
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.SemiBold,
            color = if (isDestructive) WalletzColors.Danger else WalletzColors.Info,
            enabled = confirmEnabled
        )
    }
}

@Composable
internal fun IosDeleteActionSheet(
    title: String,
    message: String,
    visible: Boolean = true,
    deleteText: String = stringResource(R.string.btn_delete_confirm),
    cancelText: String = stringResource(R.string.btn_cancel),
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val dismiss by rememberUpdatedState(onDismiss)
    val confirm by rememberUpdatedState(onConfirm)
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = visible
    if (visible) {
        BackHandler { dismiss() }
    }
    val backdrop = currentWalletzBackdrop()
    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = 0.26f)
    val sheetSpring = spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = 0.88f,
        stiffness = 390f
    )
    val sheetExitSpring = spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 450f
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (WalletzMotion.isReduced) fadeIn(snap()) else fadeIn(),
            exit = if (WalletzMotion.isReduced) fadeOut(snap()) else fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrim)
                    .pointerInput(Unit) { detectTapGestures { dismiss() } }
            )
        }
        AnimatedVisibility(
            visibleState = visibleState,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (WalletzMotion.isReduced) fadeIn(snap()) else slideInVertically(sheetSpring) { it },
            exit = if (WalletzMotion.isReduced) fadeOut(snap()) else slideOutVertically(sheetExitSpring) { it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = HigSpace.Base, vertical = HigSpace.Tight)
                    .pointerInput(Unit) { detectTapGestures { } },
                verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
            ) {
                GlassSurface(
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(HigRadius.Card),
                    accent = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    lens = GlassLens.Deep
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(HigSpace.Micro)
                        ) {
                            Text(
                                text = title,
                                style = HigType.Footnote.copy(fontWeight = FontWeight.SemiBold),
                                color = WalletzColors.MonoTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = message,
                                style = HigType.Footnote,
                                color = WalletzColors.MonoTextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = WalletzColors.Separator)
                        val deleteInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .pressOverlay(deleteInteraction)
                                .hapticClickable(
                                    interactionSource = deleteInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    confirm()
                                    dismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = deleteText,
                                style = HigType.Title3.copy(fontWeight = FontWeight.Normal),
                                color = WalletzColors.Danger,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                GlassSurface(
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(HigRadius.Card),
                    accent = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    lens = GlassLens.Deep
                ) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .pressOverlay(cancelInteraction)
                            .hapticClickable(
                                interactionSource = cancelInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = dismiss
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cancelText,
                            style = HigType.Title3.copy(fontWeight = FontWeight.SemiBold),
                            color = WalletzColors.Info,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DiscardChangesDialog(
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    val titleText = stringResource(R.string.confirm_discard_title)
    val messageText = stringResource(R.string.confirm_discard_msg)
    val discardText = stringResource(R.string.btn_discard)
    val keepEditingText = stringResource(R.string.btn_keep_editing)
    GlassDialog(
        visible = true,
        onDismissRequest = onKeepEditing,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
            Text(
                text = titleText,
                style = WalletzText.Title,
                color = WalletzColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(HigSpace.Base))
            Text(
                text = messageText,
                style = WalletzText.BodyCompact,
                color = WalletzColors.MonoTextSecondary
            )
        }
        IosAlertButtonPair(
            cancelText = keepEditingText,
            onCancel = onKeepEditing,
            confirmText = discardText,
            onConfirm = onDiscard,
            isDestructive = true
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)

@Composable
fun ConfirmCsvImportDialog(
    parsed: CsvBackupUtils.CsvImportResult,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    visible: Boolean = true
) {
    val msg = if (parsed.skippedRows > 0) {
        stringResource(
            R.string.confirm_import_csv_skipped_msg_fmt,
            parsed.transactions.size,
            parsed.needs.size,
            parsed.skippedRows
        )
    } else {
        stringResource(
            R.string.confirm_import_csv_msg_fmt,
            parsed.transactions.size,
            parsed.needs.size
        )
    }

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
            Text(stringResource(R.string.confirm_import_csv_title), style = WalletzText.Title, color = WalletzColors.TextPrimary)
            Spacer(modifier = Modifier.height(HigSpace.Base))
            Text(msg, style = WalletzText.BodyCompact, color = WalletzColors.MonoTextSecondary)
        }
        IosAlertButtonPair(
            cancelText = stringResource(R.string.btn_cancel),
            onCancel = onDismiss,
            confirmText = stringResource(R.string.btn_apply),
            onConfirm = { onConfirm(); onDismiss() }
        )
    }
}

@Composable
fun ConfirmDeleteTransactionDialog(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    visible: Boolean = true
) {
    val formattedAmount = remember(transaction.amount) {
        CurrencyUtils.formatRupiah(transaction.amount)
    }
    val message = if (transaction.transferGroupId != null) {
        stringResource(R.string.confirm_delete_transfer_msg_fmt, transaction.title, formattedAmount)
    } else {
        stringResource(R.string.confirm_delete_tx_msg_fmt, transaction.title, formattedAmount)
    }

    IosDeleteActionSheet(
        title = stringResource(R.string.confirm_delete_tx_title),
        message = message,
        visible = visible,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

@Composable
fun ConfirmDeleteNeedDialog(
    need: NeedEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    visible: Boolean = true
) {
    val formattedAmount = remember(need.estimatedCost) {
        CurrencyUtils.formatRupiah(need.estimatedCost)
    }
    val message = stringResource(R.string.confirm_delete_need_msg_fmt, need.name, formattedAmount)

    IosDeleteActionSheet(
        title = stringResource(R.string.confirm_delete_need_title),
        message = message,
        visible = visible,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

@Composable
fun InsufficientBalanceDialog(
    itemName: String,
    requiredAmount: Long,
    availableBalance: Long,
    isNeed: Boolean,
    isCrossPocket: Boolean = false,
    visible: Boolean = true,
    rebalanceSourceWallet: String? = null,
    rebalanceAmount: Long = 0L,
    onRebalanceAndContinue: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val haptics = rememberWalletzHaptics()
    LaunchedEffect(Unit) {
        haptics.heavy()
    }
    val formattedAvailable = remember(availableBalance) {
        CurrencyUtils.formatRupiah(availableBalance)
    }
    val formattedRequired = remember(requiredAmount) {
        CurrencyUtils.formatRupiah(requiredAmount)
    }
    val message = stringResource(
        when {
            isNeed -> R.string.dialog_insufficient_need_msg_fmt
            isCrossPocket -> R.string.dialog_insufficient_change_msg_fmt
            else -> R.string.dialog_insufficient_expense_msg_fmt
        },
        formattedAvailable,
        itemName,
        formattedRequired
    )

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
            Text(
                text = stringResource(R.string.dialog_insufficient_balance_title),
                style = WalletzText.Title,
                color = WalletzColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(HigSpace.Base))
            Text(
                text = message,
                style = WalletzText.BodyCompact,
                color = WalletzColors.MonoTextSecondary
            )
        }
        if (rebalanceSourceWallet != null && rebalanceAmount > 0L && onRebalanceAndContinue != null) {
            val formattedShortfall = remember(rebalanceAmount) {
                CurrencyUtils.formatRupiah(rebalanceAmount)
            }
            val displaySource = CategoryCatalog.displayPocketName(
                rebalanceSourceWallet,
                DateSyncUtils.activeIsIndonesian
            )
            IosAlertSingleButton(
                text = stringResource(R.string.btn_rebalance_continue_fmt, formattedShortfall, displaySource),
                onClick = onRebalanceAndContinue,
                fontWeight = FontWeight.SemiBold,
                color = WalletzColors.Info
            )
            IosAlertSingleButton(
                text = stringResource(R.string.btn_cancel),
                onClick = onDismiss,
                fontWeight = FontWeight.Normal,
                color = WalletzColors.MonoTextSecondary
            )
        } else {
            IosAlertSingleButton(
                text = stringResource(R.string.btn_understood),
                onClick = onDismiss,
                fontWeight = FontWeight.SemiBold,
                color = WalletzColors.Info
            )
        }
    }
}

/**
 * Kendali penutupan yang diberikan [WalletzGlassDialogSurface] ke isi dialog. Semua jalur tutup
 * (tombol, Back, tap di luar) melewati guard yang sama, jadi aksi tidak pernah jalan dua kali.
 */
@Stable

@Composable
internal fun WalletzDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    GlassDialog(
        visible = true,
        onDismissRequest = onDismiss,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
            Text(
                text = title,
                style = WalletzText.Title,
                color = WalletzColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(HigSpace.Base))
            Text(
                text = message,
                style = WalletzText.BodyCompact,
                color = WalletzColors.MonoTextSecondary
            )
        }
        IosAlertButtonPair(
            cancelText = stringResource(R.string.btn_cancel),
            onCancel = onDismiss,
            confirmText = stringResource(R.string.btn_delete_confirm),
            onConfirm = { onConfirm(); onDismiss() },
            isDestructive = true
        )
    }
}

@Composable
fun ConfirmResetMonthDialog(
    transactionCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    visible: Boolean = true
) {
    val label = remember(DateSyncUtils.activeIsIndonesian) { DateSyncUtils.formatMonthLabel(DateSyncUtils.nowMillis()) }
    var confirmText by remember { mutableStateOf("") }
    val matched = confirmText.trim().equals("RESET", ignoreCase = true)
    val confirmColor by animateColorAsState(
        // Secondary, bukan Muted: Muted hanya 4,44:1 di atas StatsCardTop (permukaan dialog kaca).
        targetValue = if (matched) WalletzColors.Danger else WalletzColors.MonoTextSecondary,
        animationSpec = WalletzMotion.color(210),
        label = "reset_confirm_color"
    )

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
            Text(stringResource(R.string.confirm_reset_month_title), style = WalletzText.Title, color = WalletzColors.TextPrimary)
            Spacer(modifier = Modifier.height(HigSpace.Base))
            Text(stringResource(R.string.confirm_reset_month_msg_fmt, label), style = WalletzText.BodyCompact, color = WalletzColors.MonoTextSecondary)
            Spacer(modifier = Modifier.height(HigSpace.Base))
            Text(stringResource(R.string.confirm_reset_month_count_fmt, transactionCount), style = WalletzText.BodyStrong, color = WalletzColors.Danger)
            Spacer(modifier = Modifier.height(HigSpace.Base))
            MonoTextField(
                value = confirmText,
                onValueChange = { confirmText = it },
                placeholder = stringResource(R.string.hint_type_reset),
                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
                requestFocus = true
            )
        }
        IosAlertButtonPair(
            cancelText = stringResource(R.string.btn_cancel),
            onCancel = onDismiss,
            confirmText = stringResource(R.string.btn_reset_month),
            onConfirm = { onConfirm(); onDismiss() },
            isDestructive = true,
            confirmEnabled = matched
        )
    }
}

@Composable
fun AboutWalletzSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current
    val releasesUrl = stringResource(R.string.about_releases_url)
    var showEulaDialog by remember { mutableStateOf(false) }

    val versionName = remember(context) {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.1.0"
        } catch (_: Exception) {
            "1.1.0"
        }
    }

    WalletzModalBottomSheet(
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
                .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFlingBehavior())
                .navigationBarsPadding()
                .padding(horizontal = HigSpace.Section, vertical = HigSpace.Tight),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
        ) {
            // Identity Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.about_title),
                        style = WalletzText.AppTitle,
                        color = WalletzColors.TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.about_subtitle),
                        style = WalletzText.BodyCompact,
                        color = WalletzColors.MonoTextMuted
                    )
                }
                GlassPill(
                    backdrop = currentWalletzBackdrop(),
                    contentPadding = PaddingValues(horizontal = HigSpace.Base, vertical = HigSpace.Micro)
                ) {
                    Text(
                        text = stringResource(R.string.about_version_fmt, versionName),
                        style = WalletzText.NumericCaption,
                        color = WalletzColors.MonoTextSecondary
                    )
                }
            }

            // Privacy & Local Architecture Card
            HigContentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .cascadeIn(1),
                shape = HigShapes.Control,
                contentPadding = PaddingValues(HigSpace.Base)
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                Text(
                    text = stringResource(R.string.about_section_privacy),
                    style = WalletzText.SectionLabel
                )
                AboutInfoRow(
                    title = stringResource(R.string.about_privacy_offline_title),
                    subtitle = stringResource(R.string.about_privacy_offline_desc)
                )
                HorizontalDivider(thickness = 1.dp, color = WalletzColors.MonoBorderSubtle)
                AboutInfoRow(
                    title = stringResource(R.string.about_privacy_preview_title),
                    subtitle = stringResource(R.string.about_privacy_preview_desc)
                )
            }
            }

            // Application Metadata & Legal Rows
            HigContentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .cascadeIn(2),
                shape = HigShapes.Control,
                contentPadding = PaddingValues(0.dp)
            ) {
                AboutMetaRow(
                    label = stringResource(R.string.about_label_developer),
                    value = stringResource(R.string.about_value_developer)
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = HigSpace.Base),
                    thickness = 1.dp,
                    color = WalletzColors.MonoBorderSubtle
                )
                AboutMetaRow(
                    label = stringResource(R.string.about_label_license),
                    value = stringResource(R.string.about_value_license),
                    isInteractive = true,
                    onClick = {
                        WalletzHaptics.click(view)
                        showEulaDialog = true
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = HigSpace.Base),
                    thickness = 1.dp,
                    color = WalletzColors.MonoBorderSubtle
                )
                AboutMetaRow(
                    label = stringResource(R.string.about_label_releases),
                    value = stringResource(R.string.about_value_releases),
                    isInteractive = true,
                    onClick = {
                        WalletzHaptics.click(view)
                        runCatching { uriHandler.openUri(releasesUrl) }
                    }
                )
            }

            // Clean Copyright Footer
            Text(
                text = stringResource(R.string.about_footer_copyright),
                style = WalletzText.Caption,
                color = WalletzColors.MonoTextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HigSpace.Micro, bottom = HigSpace.Tight)
            )
        }
    }

    if (showEulaDialog) {
        GlassDialog(
            visible = true,
            onDismissRequest = { showEulaDialog = false },
            backdrop = currentWalletzBackdrop(),
            contentPadding = PaddingValues(0.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
                Text(
                    text = stringResource(R.string.about_eula_title),
                    style = WalletzText.Title,
                    color = WalletzColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(HigSpace.Base))
                Text(
                    text = stringResource(R.string.about_eula_body),
                    style = WalletzText.BodyCompact,
                    color = WalletzColors.MonoTextSecondary
                )
            }
            IosAlertSingleButton(
                text = stringResource(R.string.btn_close),
                onClick = { showEulaDialog = false },
                fontWeight = FontWeight.Bold,
                color = WalletzColors.TextPrimary
            )
        }
    }
}

@Composable
private fun AboutInfoRow(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = WalletzText.BodyStrong,
            color = WalletzColors.TextPrimary
        )
        Text(
            text = subtitle,
            style = WalletzText.BodyCompact,
            color = WalletzColors.MonoTextSecondary
        )
    }
}

@Composable
private fun AboutMetaRow(
    label: String,
    value: String,
    isInteractive: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isInteractive && onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = HigSpace.Base, vertical = HigSpace.Base),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = WalletzText.BodyCompact,
            color = WalletzColors.MonoTextMuted
        )
        Text(
            text = value,
            style = if (isInteractive) WalletzText.BodyStrong.copy(fontSize = WalletzText.BodyCompact.fontSize) else WalletzText.BodyCompact,
            color = if (isInteractive) WalletzColors.TextPrimary else WalletzColors.MonoTextSecondary
        )
    }
}

@Composable
fun ExportReportDialog(
    monthLabel: String,
    activeMonthItemCount: Int,
    onDismiss: () -> Unit,
    onExportCsv: () -> Unit,
    onExportDocx: () -> Unit,
    visible: Boolean = true
) {
    val isDocxReady = activeMonthItemCount >= DocxReportGenerator.MIN_REQUIRED_ITEMS
    val (csvInteraction, csvScale) = rememberPressScale(scaleDown = 0.98f)
    val (docxInteraction, docxScale) = rememberPressScale(scaleDown = 0.98f)

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = HigSpace.Section, vertical = HigSpace.Card)) {
        Text(
            text = stringResource(R.string.dialog_export_title),
            style = WalletzText.Title,
            color = WalletzColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(HigSpace.Micro))
        Text(
            text = stringResource(R.string.dialog_export_subtitle),
            style = WalletzText.BodyCompact,
            color = WalletzColors.MonoTextSecondary
        )
        Spacer(modifier = Modifier.height(HigSpace.Card))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = csvScale.value
                    scaleY = csvScale.value
                }
                .clip(HigShapes.Control)
                .background(WalletzColors.FillSubtle)
                .pressOverlay(csvInteraction)
                .border(1.dp, WalletzColors.FillMuted, HigShapes.Control)
                .hapticClickable(interactionSource = csvInteraction, indication = null) {
                    onDismiss()
                    onExportCsv()
                }
                .padding(HigSpace.Card),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Micro)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(id = weightedIconRes(R.drawable.ic_file_download, FontWeight.SemiBold)),
                        contentDescription = null,
                        tint = WalletzColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.export_csv_title),
                        style = WalletzText.BodyStrong,
                        color = WalletzColors.TextPrimary
                    )
                }
                Text(
                    text = ".CSV",
                    style = WalletzText.Caption,
                    color = WalletzColors.TextPrimary
                )
            }
            Text(
                text = stringResource(R.string.export_csv_desc),
                style = WalletzText.Caption,
                color = WalletzColors.MonoTextSecondary
            )
        }

        Spacer(modifier = Modifier.height(HigSpace.Base))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = if (isDocxReady) docxScale.value else 1f
                    scaleY = if (isDocxReady) docxScale.value else 1f
                    alpha = if (isDocxReady) 1f else 0.55f
                }
                .clip(HigShapes.Control)
                .background(WalletzColors.FillSubtle)
                .then(
                    if (isDocxReady) {
                        Modifier
                            .pressOverlay(docxInteraction)
                            .hapticClickable(interactionSource = docxInteraction, indication = null) {
                                onDismiss()
                                onExportDocx()
                            }
                    } else {
                        Modifier
                    }
                )
                .border(
                    1.dp,
                    if (isDocxReady) WalletzColors.TextPrimary.copy(alpha = 0.35f) else WalletzColors.MonoBorder,
                    HigShapes.Control
                )
                .padding(HigSpace.Card),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Micro)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(id = weightedIconRes(R.drawable.ic_receipt, FontWeight.SemiBold)),
                        contentDescription = null,
                        tint = WalletzColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.export_docx_title_fmt, monthLabel),
                        style = WalletzText.BodyStrong,
                        color = WalletzColors.TextPrimary
                    )
                }
                Text(
                    text = ".DOCX",
                    style = WalletzText.Caption,
                    color = WalletzColors.TextPrimary
                )
            }
            Text(
                text = if (isDocxReady) {
                    stringResource(R.string.export_docx_desc_ready_fmt, activeMonthItemCount)
                } else {
                    stringResource(R.string.export_docx_desc_locked_fmt, activeMonthItemCount)
                },
                style = WalletzText.Caption,
                color = WalletzColors.MonoTextSecondary
            )
        }

        }
        IosAlertSingleButton(
            text = stringResource(R.string.btn_cancel),
            onClick = onDismiss,
            fontWeight = FontWeight.Normal,
            color = WalletzColors.Info
        )
    }
}

@Composable
fun WalletzDateTimePickerDialog(
    initialMillis: Long,
    includeTime: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initCal = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    var displayYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selectedYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(initCal.get(Calendar.DAY_OF_MONTH)) }
    var selectedHour by remember { mutableIntStateOf(initCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE)) }
    val pickerContext = LocalContext.current
    val pickerHaptics = rememberWalletzHaptics()
    var pickerSettled by remember { mutableStateOf(false) }
    LaunchedEffect(selectedHour, selectedMinute) {
        if (!pickerSettled) {
            pickerSettled = true
            return@LaunchedEffect
        }
        pickerHaptics.selection()
        IosTockSoundEngine.playTock(pickerContext)
    }

    val monthTitle = remember(displayYear, displayMonth, DateSyncUtils.activeIsIndonesian) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        DateSyncUtils.formatMonthLabel(cal.timeInMillis)
    }

    val daysInMonth = remember(displayYear, displayMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        buildList<Int?> {
            repeat(firstDayOffset) { add(null) }
            for (d in 1..maxDay) add(d)
            while (size % 7 != 0) add(null)
        }
    }

    val dayLabels = remember(DateSyncUtils.activeIsIndonesian) {
        if (DateSyncUtils.activeIsIndonesian) {
            listOf("M", "S", "S", "R", "K", "J", "S")
        } else {
            listOf("S", "M", "T", "W", "T", "F", "S")
        }
    }

    GlassDialog(
        visible = true,
        onDismissRequest = onDismiss,
        backdrop = currentWalletzBackdrop(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HigSpace.Card, vertical = HigSpace.Card),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                ) {
                    Text(
                        text = monthTitle,
                        style = WalletzText.ItemTitle,
                        color = WalletzColors.TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(HigShapes.Pill)
                            .background(WalletzColors.Info.copy(alpha = 0.12f))
                            .hapticClickable(haptic = HapticKind.Confirm) {
                                val nowCal = Calendar.getInstance()
                                displayYear = nowCal.get(Calendar.YEAR)
                                displayMonth = nowCal.get(Calendar.MONTH)
                                selectedYear = nowCal.get(Calendar.YEAR)
                                selectedMonth = nowCal.get(Calendar.MONTH)
                                selectedDay = nowCal.get(Calendar.DAY_OF_MONTH)
                                selectedHour = nowCal.get(Calendar.HOUR_OF_DAY)
                                selectedMinute = nowCal.get(Calendar.MINUTE)
                                IosTockSoundEngine.playTock(pickerContext)
                            }
                            .padding(horizontal = HigSpace.Tight, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.btn_today),
                            style = WalletzText.NumericCaption,
                            color = WalletzColors.Info
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)) {
                    Box(
                        modifier = Modifier
                            .size(HigSize.MinTouch)
                            .clip(CircleShape)
                            .hapticClickable {
                                if (displayMonth == Calendar.JANUARY) {
                                    displayMonth = Calendar.DECEMBER
                                    displayYear--
                                } else {
                                    displayMonth--
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        HigChevron(pointsEnd = false, color = WalletzColors.Info)
                    }
                    Box(
                        modifier = Modifier
                            .size(HigSize.MinTouch)
                            .clip(CircleShape)
                            .hapticClickable {
                                if (displayMonth == Calendar.DECEMBER) {
                                    displayMonth = Calendar.JANUARY
                                    displayYear++
                                } else {
                                    displayMonth++
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        HigChevron(pointsEnd = true, color = WalletzColors.Info)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                dayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = WalletzText.Caption,
                        color = WalletzColors.MonoTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Micro)) {
                daysInMonth.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            if (day == null) {
                                Spacer(modifier = Modifier.weight(1f).height(36.dp))
                            } else {
                                val isSelected = day == selectedDay &&
                                    displayMonth == selectedMonth &&
                                    displayYear == selectedYear
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) WalletzColors.Info else Color.Transparent)
                                        .hapticClickable {
                                            selectedYear = displayYear
                                            selectedMonth = displayMonth
                                            selectedDay = day
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = if (isSelected) WalletzText.BodyStrong else WalletzText.BodyCompact,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else WalletzColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (includeTime) {
                HorizontalDivider(thickness = 0.5.dp, color = WalletzColors.Separator)
                IosWheelTimePicker(
                    hour = selectedHour,
                    minute = selectedMinute,
                    onHourChange = { selectedHour = it },
                    onMinuteChange = { selectedMinute = it }
                )
            }
        }
        IosAlertButtonPair(
            cancelText = stringResource(R.string.btn_cancel),
            onCancel = onDismiss,
            confirmText = stringResource(R.string.btn_save),
            onConfirm = {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, selectedYear)
                    set(Calendar.MONTH, selectedMonth)
                    set(Calendar.DAY_OF_MONTH, selectedDay)
                    if (includeTime) {
                        set(Calendar.HOUR_OF_DAY, selectedHour)
                        set(Calendar.MINUTE, selectedMinute)
                    }
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onConfirm(cal.timeInMillis)
            }
        )
    }
}



@Composable
private fun IosWheelTimePicker(
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(HigShapes.Small)
                .background(WalletzColors.FillSubtle)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IosWheelColumn(
                count = 24,
                selectedIndex = hour.coerceIn(0, 23),
                onSelectedIndexChange = onHourChange,
                modifier = Modifier.width(64.dp)
            )
            Text(
                text = ":",
                style = WalletzText.Title,
                color = WalletzColors.MonoTextSecondary,
                modifier = Modifier.padding(horizontal = HigSpace.Tight)
            )
            IosWheelColumn(
                count = 60,
                selectedIndex = minute.coerceIn(0, 59),
                onSelectedIndexChange = onMinuteChange,
                modifier = Modifier.width(64.dp)
            )
        }
    }
}

@Composable
private fun IosWheelColumn(
    count: Int,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberWalletzHaptics()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, count - 1))
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val currentOnSelect by rememberUpdatedState(onSelectedIndexChange)

    val centeredIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - center) }?.index
        }
    }

    LaunchedEffect(listState) {
        var lastTicked = selectedIndex
        snapshotFlow { centeredIndex }.collect { idx ->
            if (idx != null && idx != lastTicked) {
                if (listState.isScrollInProgress) {
                    haptics.selection()
                }
                lastTicked = idx
                currentOnSelect(idx)
            }
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapBehavior,
        contentPadding = PaddingValues(vertical = 36.dp),
        modifier = modifier.height(108.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(count) { index ->
            val isCentered = index == (centeredIndex ?: selectedIndex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "%02d".format(index),
                    style = if (isCentered) WalletzText.Title else WalletzText.Body,
                    color = if (isCentered) WalletzColors.TextPrimary else WalletzColors.MonoTextMuted.copy(alpha = 0.52f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
