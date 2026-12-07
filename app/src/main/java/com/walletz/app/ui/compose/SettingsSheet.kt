package com.walletz.app.ui.compose

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.notification.PendingDraftStore
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.GlassSheet
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigRow
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.MotionLabStore
import com.walletz.app.ui.hig.MotionPreset
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzText

@Composable
fun SettingsSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onExportReport: () -> Unit,
    onImportCsv: () -> Unit,
    onOpenMotionLab: () -> Unit = {}
) {
    val context = LocalContext.current
    val backdrop = currentWalletzBackdrop()
    var notifListenerEnabled by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            notifListenerEnabled = PendingDraftStore.isNotificationAccessEnabled(context)
        }
    }

    GlassSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        shrinkBackdrop = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Card)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.menu_settings),
                    style = WalletzText.Title,
                    color = WalletzColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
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
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                HigRow(
                    title = stringResource(R.string.menu_export_report),
                    showChevron = true,
                    leading = {
                        Icon(
                            painter = painterResource(id = weightedIconRes(R.drawable.ic_file_download, androidx.compose.ui.text.font.FontWeight.SemiBold)),
                            contentDescription = null,
                            tint = WalletzColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onDismiss()
                        onExportReport()
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(start = HigSize.RowTextStartWithIcon))
                HigRow(
                    title = stringResource(R.string.menu_import_csv),
                    showChevron = true,
                    leading = {
                        Icon(
                            painter = painterResource(id = weightedIconRes(R.drawable.ic_file_upload, androidx.compose.ui.text.font.FontWeight.SemiBold)),
                            contentDescription = null,
                            tint = WalletzColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        onDismiss()
                        onImportCsv()
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(start = HigSize.RowTextStartWithIcon))
                HigRow(
                    title = stringResource(R.string.menu_auto_draft_notif),
                    showChevron = true,
                    leading = {
                        Icon(
                            painter = painterResource(id = weightedIconRes(R.drawable.ic_receipt, androidx.compose.ui.text.font.FontWeight.SemiBold)),
                            contentDescription = null,
                            tint = if (notifListenerEnabled) WalletzColors.Income else WalletzColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailing = {
                        Box(
                            modifier = Modifier
                                .clip(HigShapes.Pill)
                                .background(
                                    if (notifListenerEnabled) WalletzColors.Income.copy(alpha = 0.14f)
                                    else WalletzColors.FillSubtle
                                )
                                .padding(horizontal = HigSpace.Tight, vertical = HigSpace.Micro)
                        ) {
                            Text(
                                text = stringResource(
                                    if (notifListenerEnabled) R.string.auto_draft_status_on else R.string.auto_draft_status_off
                                ),
                                style = WalletzText.NumericCaption,
                                color = if (notifListenerEnabled) WalletzColors.Income else WalletzColors.MonoTextMuted
                            )
                        }
                    },
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                )
                WalletzHairlineDivider(modifier = Modifier.padding(start = HigSize.RowTextStartWithIcon))
                val activePresetRes = when (MotionLabStore.config.preset) {
                    MotionPreset.LIQUID -> R.string.motion_preset_liquid
                    MotionPreset.SNAPPY -> R.string.motion_preset_snappy
                    MotionPreset.PLAYFUL -> R.string.motion_preset_playful
                    MotionPreset.CALM -> R.string.motion_preset_calm
                    MotionPreset.CUSTOM -> R.string.motion_preset_custom
                }
                HigRow(
                    title = stringResource(R.string.menu_motion_lab),
                    showChevron = true,
                    leading = {
                        Icon(
                            painter = painterResource(id = weightedIconRes(R.drawable.ic_tune, androidx.compose.ui.text.font.FontWeight.SemiBold)),
                            contentDescription = null,
                            tint = WalletzColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailing = {
                        Box(
                            modifier = Modifier
                                .clip(HigShapes.Pill)
                                .background(WalletzColors.FillSubtle)
                                .padding(horizontal = HigSpace.Tight, vertical = HigSpace.Micro)
                        ) {
                            Text(
                                text = stringResource(activePresetRes),
                                style = WalletzText.NumericCaption,
                                color = WalletzColors.TextSecondary
                            )
                        }
                    },
                    onClick = {
                        onDismiss()
                        onOpenMotionLab()
                    }
                )
            }
        }
    }
}
