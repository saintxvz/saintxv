package com.walletz.app.ui.compose

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.ui.hig.GlassButton
import com.walletz.app.ui.hig.GlassSheet
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils

object OnboardingStore {
    private const val PREFS_NAME = "walletz_onboarding"
    private const val KEY_DONE = "completed_v1"

    fun isCompleted(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DONE, false)

    fun markCompleted(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DONE, true)
            .apply()
    }
}

/**
 * Calm 2-step iOS first-time onboarding:
 * Step 1: Optional starting Cash balance.
 * Step 2: Optional Auto-Draft Notification access for QRIS/e-wallets.
 */
@Composable
fun WalletzOnboardingSheet(
    visible: Boolean,
    onSaveOpeningBalance: (Long) -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val backdrop = currentWalletzBackdrop()
    val haptics = rememberWalletzHaptics()
    var step by remember(visible) { mutableIntStateOf(0) }
    var balanceText by remember(visible) { mutableStateOf("") }

    GlassSheet(
        visible = visible,
        onDismissRequest = {
            OnboardingStore.markCompleted(context)
            onFinish()
        },
        backdrop = backdrop,
        shrinkBackdrop = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Card),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Step indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(2) { idx ->
                    val active = idx == step
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 20.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(if (active) WalletzColors.Info else WalletzColors.FillMuted)
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn(WalletzMotion.enter(200)) + slideInHorizontally { it / 4 })
                        .togetherWith(fadeOut(WalletzMotion.exit(140)) + slideOutHorizontally { -it / 4 })
                },
                label = "onboarding_step"
            ) { currentStep ->
                if (currentStep == 0) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(WalletzColors.Info.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_wallet_cash),
                                contentDescription = null,
                                tint = WalletzColors.Info,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.onboarding_step1_title),
                            style = WalletzText.Title,
                            color = WalletzColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.onboarding_step1_desc),
                            style = WalletzText.BodyCompact,
                            color = WalletzColors.MonoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        HigContentCard(modifier = Modifier.fillMaxWidth()) {
                            MonoHeroAmountField(
                                value = balanceText,
                                onValueChange = { balanceText = it },
                                autoFocus = false
                            )
                        }
                        Spacer(modifier = Modifier.height(HigSpace.Micro))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                        ) {
                            GlassButton(
                                text = stringResource(R.string.onboarding_skip),
                                onClick = {
                                    haptics.tick()
                                    step = 1
                                },
                                backdrop = backdrop,
                                useBackdrop = false,
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                text = stringResource(R.string.onboarding_next),
                                onClick = {
                                    val amt = CurrencyUtils.parseAmount(balanceText, allowNegative = false)
                                    if (amt > 0L) {
                                        onSaveOpeningBalance(amt)
                                    }
                                    haptics.confirm()
                                    step = 1
                                },
                                backdrop = backdrop,
                                prominent = true,
                                useBackdrop = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(WalletzColors.Income.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_receipt),
                                contentDescription = null,
                                tint = WalletzColors.Income,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.onboarding_step2_title),
                            style = WalletzText.Title,
                            color = WalletzColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.onboarding_step2_desc),
                            style = WalletzText.BodyCompact,
                            color = WalletzColors.MonoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        GlassButton(
                            text = stringResource(R.string.onboarding_enable_notif),
                            onClick = {
                                haptics.selection()
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            backdrop = backdrop,
                            useBackdrop = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassButton(
                            text = stringResource(R.string.onboarding_finish),
                            onClick = {
                                haptics.confirm()
                                OnboardingStore.markCompleted(context)
                                onFinish()
                            },
                            backdrop = backdrop,
                            prominent = true,
                            useBackdrop = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
