package com.walletz.app.ui.compose

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.hig.GlassButton
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.GlassSheet
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigRow
import com.walletz.app.ui.hig.HigSearchField
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.tabular
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.NaturalTxParser
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * #20 (Batch B #3) & #35: Apple Wallet Receipt Detail Sheet with Anchor-Origin expansion.
 */
@Composable
fun TransactionReceiptSheet(
    visible: Boolean,
    transaction: TransactionEntity?,
    anchorBounds: Rect? = null,
    onDismiss: () -> Unit,
    onEdit: (TransactionEntity) -> Unit,
    onRepeat: (TransactionEntity) -> Unit,
    onCopyAmount: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit
) {
    var cachedTx by remember { mutableStateOf(transaction) }
    if (transaction != null) cachedTx = transaction
    LaunchedEffect(visible) {
        if (!visible && cachedTx != null) {
            delay(280L)
            cachedTx = null
        }
    }
    val tx = cachedTx ?: return
    val backdrop = currentWalletzBackdrop()
    val isIncome = tx.type == CategoryCatalog.TYPE_INCOME
    val isTransfer = tx.type == CategoryCatalog.TYPE_TRANSFER
    val catColor = WalletzColors.categoryColor(tx.category)

    GlassSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        shrinkBackdrop = false,
        morphFromFab = anchorBounds != null,
        morphAnchor = anchorBounds
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Card)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(catColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = categoryIconRes(tx.category)),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(HigSpace.Base))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.title,
                        style = WalletzText.Title,
                        color = WalletzColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = DateSyncUtils.formatTransactionDate(tx.timestamp),
                        style = WalletzText.Caption,
                        color = WalletzColors.MonoTextSecondary
                    )
                }
                GlassIconButton(
                    backdrop = backdrop,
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

            HigContentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .opticalRimBorder(HigShapes.Card),
                contentPadding = PaddingValues(HigSpace.Card)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                    Text(
                        text = if (isTransfer) {
                            CurrencyUtils.formatRupiah(tx.amount)
                        } else {
                            CurrencyUtils.formatSignedRupiah(tx.amount, isIncome)
                        },
                        style = WalletzText.HeroBalance.tabular(),
                        color = when {
                            isTransfer -> WalletzColors.TextPrimary
                            isIncome -> WalletzColors.Income
                            else -> WalletzColors.TextPrimary
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    WalletzHairlineDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.label_category),
                            style = WalletzText.Caption,
                            color = WalletzColors.MonoTextSecondary
                        )
                        Text(
                            text = CategoryCatalog.displayCategory(tx.category, DateSyncUtils.activeIsIndonesian),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.label_wallet_source),
                            style = WalletzText.Caption,
                            color = WalletzColors.MonoTextSecondary
                        )
                        Text(
                            text = CategoryCatalog.displayPocketName(tx.walletSource, DateSyncUtils.activeIsIndonesian),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                    }
                    if (tx.note.isNotBlank() && !CategoryCatalog.isBoilerplateNote(tx.note)) {
                        WalletzHairlineDivider()
                        Text(
                            text = tx.note,
                            style = WalletzText.BodyCompact,
                            color = WalletzColors.MonoTextSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
            ) {
                GlassButton(
                    text = stringResource(R.string.action_edit),
                    onClick = {
                        onDismiss()
                        onEdit(tx)
                    },
                    backdrop = backdrop,
                    prominent = true,
                    useBackdrop = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = stringResource(R.string.action_repeat_quick),
                    onClick = {
                        onDismiss()
                        onRepeat(tx)
                    },
                    backdrop = backdrop,
                    useBackdrop = false,
                    modifier = Modifier.weight(1f)
                )
            }

            HigContentCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                HigRow(
                    title = stringResource(R.string.action_copy_amount),
                    onClick = {
                        onCopyAmount(tx)
                        onDismiss()
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(horizontal = HigSpace.Base))
                HigRow(
                    title = stringResource(R.string.btn_delete_confirm),
                    trailing = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = null,
                            tint = WalletzColors.Danger,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onDismiss()
                        onDelete(tx)
                    }
                )
            }
        }
    }
}

/**
 * #19: Long-Press Balance Card Context Menu Sheet.
 */
@Composable
fun BalanceContextMenuSheet(
    visible: Boolean,
    isBalanceHidden: Boolean,
    onDismiss: () -> Unit,
    onCopyBalance: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onQuickTransfer: () -> Unit,
    onQuickIncome: () -> Unit
) {
    val backdrop = currentWalletzBackdrop()
    GlassSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        shrinkBackdrop = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
        ) {
            Text(
                text = stringResource(R.string.label_current_balance),
                style = WalletzText.Title,
                color = WalletzColors.TextPrimary
            )
            HigContentCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                HigRow(
                    title = stringResource(R.string.action_copy_balance),
                    onClick = {
                        onCopyBalance()
                        onDismiss()
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(horizontal = HigSpace.Base))
                HigRow(
                    title = stringResource(if (isBalanceHidden) R.string.action_show_balance else R.string.action_hide_balance),
                    onClick = {
                        onTogglePrivacy()
                        onDismiss()
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(horizontal = HigSpace.Base))
                HigRow(
                    title = stringResource(R.string.action_quick_transfer),
                    onClick = {
                        onDismiss()
                        onQuickTransfer()
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(horizontal = HigSpace.Base))
                HigRow(
                    title = stringResource(R.string.action_quick_income),
                    onClick = {
                        onDismiss()
                        onQuickIncome()
                    }
                )
            }
        }
    }
}
