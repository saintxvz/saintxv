package com.walletz.app.ui.compose

import com.walletz.app.ui.hig.HapticWeight
import com.walletz.app.ui.hig.MotionLabStore

import androidx.compose.runtime.getValue

import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.HigSpace

enum class HapticKind {
    None,
    Selection,
    Tick,
    Click,
    Soft,
    Rigid,
    Confirm,
    Heavy,
    Reject
}

/**
 * Satu pintu haptic untuk seluruh aplikasi (Compose & View).
 * Memakai View.performHapticFeedback dengan FLAG_IGNORE_VIEW_SETTING dan FLAG_IGNORE_GLOBAL_SETTING.
 */
@Stable
class WalletzHaptics internal constructor(private val view: View) {
    fun perform(kind: HapticKind) = perform(view, kind)
    fun selection() = perform(HapticKind.Selection)
    fun click() = perform(HapticKind.Click)
    fun tick() = perform(HapticKind.Tick)
    fun soft() = perform(HapticKind.Soft)
    fun rigid() = perform(HapticKind.Rigid)
    fun confirm() = perform(HapticKind.Confirm)
    fun heavy() = perform(HapticKind.Heavy)
    fun reject() = perform(HapticKind.Reject)

    companion object {
        internal fun constantFor(kind: HapticKind, sdkInt: Int): Int? = when (kind) {
            HapticKind.None -> null
            HapticKind.Selection -> HapticFeedbackConstants.CLOCK_TICK
            HapticKind.Tick -> HapticFeedbackConstants.CLOCK_TICK
            HapticKind.Click -> HapticFeedbackConstants.VIRTUAL_KEY
            HapticKind.Soft -> HapticFeedbackConstants.TEXT_HANDLE_MOVE
            HapticKind.Rigid -> HapticFeedbackConstants.KEYBOARD_TAP
            HapticKind.Confirm ->
                if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.LONG_PRESS
            HapticKind.Heavy -> HapticFeedbackConstants.LONG_PRESS
            HapticKind.Reject ->
                if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
                else HapticFeedbackConstants.LONG_PRESS
        }

        private fun tapticConstantFor(kind: HapticKind, sdkInt: Int): Int? = when {
            sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> when (kind) {
                HapticKind.None -> null
                HapticKind.Selection -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                HapticKind.Tick -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                HapticKind.Click -> HapticFeedbackConstants.SEGMENT_TICK
                HapticKind.Soft -> HapticFeedbackConstants.GESTURE_END
                HapticKind.Rigid -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                HapticKind.Confirm -> HapticFeedbackConstants.CONFIRM
                HapticKind.Heavy -> HapticFeedbackConstants.CONTEXT_CLICK
                HapticKind.Reject -> HapticFeedbackConstants.REJECT
            }
            else -> constantFor(kind, sdkInt)
        }

        @Suppress("DEPRECATION")
        private const val FORCE_HAPTIC_FLAGS =
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING

        private fun isTranssionRom(): Boolean {
            val m = Build.MANUFACTURER.orEmpty().lowercase()
            return "infinix" in m || "tecno" in m || "itel" in m
        }

        private fun vibrateDirect(context: Context, kind: HapticKind) {
            if (MotionLabStore.config.hapticWeight == HapticWeight.OFF) return
            val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
            if (!vibrator.hasVibrator()) return
            val ampScale = MotionLabStore.hapticAmpScale
            val durScale = MotionLabStore.hapticDurScale
            val amp = if (vibrator.hasAmplitudeControl()) {
                val base = when (kind) {
                    HapticKind.Selection -> 75
                    HapticKind.Tick -> 110
                    HapticKind.Soft -> 125
                    HapticKind.Click -> 155
                    HapticKind.Rigid -> 185
                    HapticKind.Confirm -> 210
                    HapticKind.Heavy -> 240
                    HapticKind.Reject -> 210
                    HapticKind.None -> return
                }
                (base * ampScale).toInt().coerceIn(24, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            fun d(ms: Long): Long = (ms * durScale).toLong().coerceIn(4L, 38L)
            val effect = when (kind) {
                HapticKind.None -> return
                HapticKind.Selection -> VibrationEffect.createOneShot(d(6L), amp)
                HapticKind.Tick -> VibrationEffect.createOneShot(d(10L), amp)
                HapticKind.Soft -> VibrationEffect.createOneShot(d(12L), amp)
                HapticKind.Click -> VibrationEffect.createOneShot(d(14L), amp)
                HapticKind.Rigid -> VibrationEffect.createOneShot(d(16L), amp)
                HapticKind.Confirm -> VibrationEffect.createOneShot(d(22L), amp)
                HapticKind.Heavy -> VibrationEffect.createOneShot(d(26L), amp)
                HapticKind.Reject -> VibrationEffect.createWaveform(
                    longArrayOf(0L, d(14L), 45L, d(22L)),
                    intArrayOf(0, amp, 0, amp),
                    -1
                )
            }
            runCatching { vibrator.vibrate(effect) }
        }

        fun perform(view: View?, kind: HapticKind) {
            if (view == null) return
            val weight = MotionLabStore.config.hapticWeight
            if (weight == HapticWeight.OFF) return
            val constant = tapticConstantFor(kind, Build.VERSION.SDK_INT) ?: return
            if (isTranssionRom() || weight != HapticWeight.CRISP) {
                vibrateDirect(view.context, kind)
                return
            }
            val handled = view.performHapticFeedback(constant, FORCE_HAPTIC_FLAGS)
            if (!handled) {
                vibrateDirect(view.context, kind)
            }
        }

        fun click(view: View?) = perform(view, HapticKind.Click)

        fun attachButtonHaptics(dialog: AlertDialog) {
            val buttons = intArrayOf(
                AlertDialog.BUTTON_POSITIVE,
                AlertDialog.BUTTON_NEGATIVE,
                AlertDialog.BUTTON_NEUTRAL
            )
            for (id in buttons) {
                val button = dialog.getButton(id) ?: continue
                button.setOnTouchListener { v, event ->
                    if (event.actionMasked == MotionEvent.ACTION_UP && v.isEnabled) {
                        val inside = event.x >= 0f && event.x <= v.width &&
                            event.y >= 0f && event.y <= v.height
                        if (inside) click(v)
                    }
                    false
                }
            }
        }
    }
}

@Composable
fun rememberWalletzHaptics(): WalletzHaptics {
    val view = LocalView.current
    return remember(view) { WalletzHaptics(view) }
}

@Composable
fun Modifier.hapticClickable(
    interactionSource: MutableInteractionSource,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    haptic: HapticKind = HapticKind.Click,
    onClick: () -> Unit
): Modifier {
    val haptics = rememberWalletzHaptics()
    return this.clickable(
        interactionSource = interactionSource,
        indication = indication,
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = role,
        onClick = {
            haptics.perform(haptic)
            onClick()
        }
    )
}

@Composable
fun Modifier.hapticClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    haptic: HapticKind = HapticKind.Click,
    onClick: () -> Unit
): Modifier {
    val haptics = rememberWalletzHaptics()
    return this.clickable(
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = role,
        onClick = {
            haptics.perform(haptic)
            onClick()
        }
    )
}

@Composable
fun HapticDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    haptic: HapticKind = HapticKind.Click,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val haptics = rememberWalletzHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = HigSize.MinTouch)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.perform(haptic)
                    onClick()
                }
            )
            .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HigSpace.Base)
    ) {
        if (leadingIcon != null) leadingIcon()
        Box(modifier = Modifier.weight(1f)) {
            text()
        }
        if (trailingIcon != null) trailingIcon()
    }
}

private class HapticSnackbarData(
    private val delegate: SnackbarData,
    private val haptics: WalletzHaptics
) : SnackbarData by delegate {
    override fun performAction() {
        haptics.click()
        delegate.performAction()
    }
}

@Composable
fun SnackbarData.withHaptics(): SnackbarData {
    val haptics = rememberWalletzHaptics()
    return remember(this, haptics) { HapticSnackbarData(this, haptics) }
}
