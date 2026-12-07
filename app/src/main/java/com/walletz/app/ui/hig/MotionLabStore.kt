package com.walletz.app.ui.hig

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlin.math.sqrt
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class MotionPreset(val key: String) {
    LIQUID("liquid"),
    SNAPPY("snappy"),
    PLAYFUL("playful"),
    CALM("calm"),
    CUSTOM("custom")
}

enum class TockSoundProfile(val key: String) {
    GLASS("glass"),
    MECHANICAL("mechanical"),
    WOOD("wood"),
    OFF("off")
}

enum class HapticWeight(val key: String) {
    WHISPER("whisper"),
    CRISP("crisp"),
    HEAVY("heavy"),
    OFF("off")
}

enum class ShakeAction(val key: String) {
    HIDE_BALANCE("hide"),
    QUICK_EXPENSE("expense"),
    OFF("off")
}

enum class BalanceTapAction(val key: String) {
    HIDE_BALANCE("hide"),
    COPY_BALANCE("copy")
}

enum class SparklineAccent(
    val key: String,
    val lightColor: Color,
    val darkColor: Color
) {
    BLUE("blue", Color(0xFF007AFF), Color(0xFF0A84FF)),
    EMERALD("emerald", Color(0xFF34C759), Color(0xFF30D158)),
    AMBER("amber", Color(0xFFFF9500), Color(0xFFFF9F0A)),
    ROSE("rose", Color(0xFFFF2D55), Color(0xFFFF375F)),
    MONO("mono", Color(0xFF111113), Color(0xFFFFFFFF));

    fun resolve(isDark: Boolean): Color = if (isDark) darkColor else lightColor
}

data class MotionLabConfig(
    val preset: MotionPreset = MotionPreset.LIQUID,
    val speedScale: Float = 1.00f,     // Guardrail: 0.65f..1.45f
    val bounciness: Float = 0.45f,     // Guardrail: 0.0f..1.0f
    val response: Float = 0.50f,       // Guardrail: 0.0f..1.0f
    val lensSwell: Float = 0.70f,      // Guardrail: 0.0f..1.0f
    val tiltStrength: Float = 0.55f,   // Guardrail: 0.0f..1.0f
    val glassFrost: Float = 0.45f,     // Guardrail: 0.0f (Crystal)..1.0f (Deep Frosted)
    val soundProfile: TockSoundProfile = TockSoundProfile.GLASS,
    val hapticWeight: HapticWeight = HapticWeight.CRISP,
    val shakeAction: ShakeAction = ShakeAction.HIDE_BALANCE,
    val balanceTapAction: BalanceTapAction = BalanceTapAction.HIDE_BALANCE,
    val sparklineAccent: SparklineAccent = SparklineAccent.BLUE,
    val sparklineGlow: Float = 0.65f   // Guardrail: 0.0f (Crisp)..1.0f (Luminous)
) {
    private fun Float.safeClamp(min: Float, max: Float, fallback: Float): Float =
        (if (isNaN() || isInfinite()) fallback else this).coerceIn(min, max)

    fun clamped(): MotionLabConfig = copy(
        speedScale = speedScale.safeClamp(0.65f, 1.45f, 1.00f),
        bounciness = bounciness.safeClamp(0.0f, 1.0f, 0.45f),
        response = response.safeClamp(0.0f, 1.0f, 0.50f),
        lensSwell = lensSwell.safeClamp(0.0f, 1.0f, 0.70f),
        tiltStrength = tiltStrength.safeClamp(0.0f, 1.0f, 0.55f),
        glassFrost = glassFrost.safeClamp(0.0f, 1.0f, 0.45f),
        sparklineGlow = sparklineGlow.safeClamp(0.0f, 1.0f, 0.65f)
    )
}

object MotionLabStore {
    private const val PREFS_NAME = "walletz_motion_lab"
    private const val KEY_PRESET = "preset"
    private const val KEY_SPEED = "speed"
    private const val KEY_BOUNCE = "bounce"
    private const val KEY_RESPONSE = "response"
    private const val KEY_SWELL = "swell"
    private const val KEY_TILT = "tilt"
    private const val KEY_FROST = "frost"
    private const val KEY_SOUND = "sound"
    private const val KEY_HAPTIC = "haptic"
    private const val KEY_SHAKE = "shake"
    private const val KEY_BAL_TAP = "bal_tap"
    private const val KEY_SPARK_ACCENT = "spark_accent"
    private const val KEY_SPARK_GLOW = "spark_glow"

    @Volatile
    private var loaded = false

    var config: MotionLabConfig by mutableStateOf(MotionLabConfig())
        private set

    fun presetConfig(preset: MotionPreset): MotionLabConfig {
        val c = config
        return when (preset) {
            MotionPreset.LIQUID -> c.copy(
                preset = MotionPreset.LIQUID,
                speedScale = 1.00f,
                bounciness = 0.45f,
                response = 0.50f,
                lensSwell = 0.70f,
                tiltStrength = 0.55f,
                glassFrost = 0.45f
            )
            MotionPreset.SNAPPY -> c.copy(
                preset = MotionPreset.SNAPPY,
                speedScale = 1.35f,
                bounciness = 0.15f,
                response = 0.88f,
                lensSwell = 0.45f,
                tiltStrength = 0.40f,
                glassFrost = 0.35f
            )
            MotionPreset.PLAYFUL -> c.copy(
                preset = MotionPreset.PLAYFUL,
                speedScale = 0.92f,
                bounciness = 0.85f,
                response = 0.45f,
                lensSwell = 1.00f,
                tiltStrength = 0.85f,
                glassFrost = 0.25f
            )
            MotionPreset.CALM -> c.copy(
                preset = MotionPreset.CALM,
                speedScale = 0.72f,
                bounciness = 0.10f,
                response = 0.25f,
                lensSwell = 0.35f,
                tiltStrength = 0.25f,
                glassFrost = 0.75f
            )
            MotionPreset.CUSTOM -> c.copy(preset = MotionPreset.CUSTOM)
        }
    }

    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            runCatching {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val preset = MotionPreset.entries.firstOrNull { it.key == prefs.getString(KEY_PRESET, MotionPreset.LIQUID.key) } ?: MotionPreset.LIQUID
                val sound = TockSoundProfile.entries.firstOrNull { it.key == prefs.getString(KEY_SOUND, TockSoundProfile.GLASS.key) } ?: TockSoundProfile.GLASS
                val haptic = HapticWeight.entries.firstOrNull { it.key == prefs.getString(KEY_HAPTIC, HapticWeight.CRISP.key) } ?: HapticWeight.CRISP
                val shake = ShakeAction.entries.firstOrNull { it.key == prefs.getString(KEY_SHAKE, ShakeAction.HIDE_BALANCE.key) } ?: ShakeAction.HIDE_BALANCE
                val balTap = BalanceTapAction.entries.firstOrNull { it.key == prefs.getString(KEY_BAL_TAP, BalanceTapAction.HIDE_BALANCE.key) } ?: BalanceTapAction.HIDE_BALANCE
                val sparkAcc = SparklineAccent.entries.firstOrNull { it.key == prefs.getString(KEY_SPARK_ACCENT, SparklineAccent.BLUE.key) } ?: SparklineAccent.BLUE
                config = MotionLabConfig(
                    preset = preset,
                    speedScale = prefs.getFloat(KEY_SPEED, 1.00f),
                    bounciness = prefs.getFloat(KEY_BOUNCE, 0.45f),
                    response = prefs.getFloat(KEY_RESPONSE, 0.50f),
                    lensSwell = prefs.getFloat(KEY_SWELL, 0.70f),
                    tiltStrength = prefs.getFloat(KEY_TILT, 0.55f),
                    glassFrost = prefs.getFloat(KEY_FROST, 0.45f),
                    soundProfile = sound,
                    hapticWeight = haptic,
                    shakeAction = shake,
                    balanceTapAction = balTap,
                    sparklineAccent = sparkAcc,
                    sparklineGlow = prefs.getFloat(KEY_SPARK_GLOW, 0.65f)
                ).clamped()
            }.onFailure {
                config = MotionLabConfig()
            }
            loaded = true
        }
    }

    fun update(context: Context, next: MotionLabConfig) {
        val safe = next.clamped()
        config = safe
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PRESET, safe.preset.key)
            .putFloat(KEY_SPEED, safe.speedScale)
            .putFloat(KEY_BOUNCE, safe.bounciness)
            .putFloat(KEY_RESPONSE, safe.response)
            .putFloat(KEY_SWELL, safe.lensSwell)
            .putFloat(KEY_TILT, safe.tiltStrength)
            .putFloat(KEY_FROST, safe.glassFrost)
            .putString(KEY_SOUND, safe.soundProfile.key)
            .putString(KEY_HAPTIC, safe.hapticWeight.key)
            .putString(KEY_SHAKE, safe.shakeAction.key)
            .putString(KEY_BAL_TAP, safe.balanceTapAction.key)
            .putString(KEY_SPARK_ACCENT, safe.sparklineAccent.key)
            .putFloat(KEY_SPARK_GLOW, safe.sparklineGlow)
            .apply()
    }

    fun applyPreset(context: Context, preset: MotionPreset) {
        update(context, presetConfig(preset))
    }

    fun reset(context: Context) {
        update(context, MotionLabConfig())
    }

    val isDefault: Boolean
        get() = config == MotionLabConfig()

    fun scaleDuration(baseMs: Int): Int {
        if (baseMs <= 0) return 0
        return (baseMs / config.speedScale.coerceIn(0.65f, 1.45f)).roundToInt().coerceIn(35, 1200)
    }

    val liquidDamping: Float get() = (0.88f - config.bounciness * 0.40f).coerceIn(0.46f, 0.92f)
    val liquidStiffness: Float get() = (260f + config.response * 360f).coerceIn(260f, 620f)
    val bouncyDamping: Float get() = (0.90f - config.bounciness * 0.42f).coerceIn(0.46f, 0.92f)
    val smoothStiffness: Float get() = (240f + config.response * 300f).coerceIn(240f, 540f)
    val lensScaleX: Float get() = (1.04f + config.lensSwell * 0.20f).coerceIn(1.04f, 1.24f)
    val lensScaleY: Float get() = (1.06f + config.lensSwell * 0.34f).coerceIn(1.06f, 1.40f)
    val lensReleaseDamping: Float get() = (0.76f - config.bounciness * 0.34f).coerceIn(0.40f, 0.80f)
    val tiltMultiplier: Float get() = (config.tiltStrength * 1.8f).coerceIn(0f, 1.8f)

    // Guardrailed Glass Material Clarity optics (Crystal -> Deep Frosted)
    val glassRegularAlphaDark: Float get() = (0.34f + config.glassFrost * 0.44f).coerceIn(0.34f, 0.78f)
    val glassClearAlphaDark: Float get() = (0.20f + config.glassFrost * 0.28f).coerceIn(0.20f, 0.48f)
    val glassRegularAlphaLight: Float get() = (0.22f + config.glassFrost * 0.46f).coerceIn(0.22f, 0.68f)
    val glassClearAlphaLight: Float get() = (0.12f + config.glassFrost * 0.24f).coerceIn(0.12f, 0.36f)
    val glassBlurDp: Dp get() = (2f + config.glassFrost.coerceIn(0f, 1f) * 14f).coerceIn(2f, 16f).dp

    // Haptic Weight multipliers
    val hapticAmpScale: Float get() = when (config.hapticWeight) {
        HapticWeight.WHISPER -> 0.50f
        HapticWeight.CRISP -> 1.00f
        HapticWeight.HEAVY -> 1.38f
        HapticWeight.OFF -> 0f
    }
    val hapticDurScale: Float get() = when (config.hapticWeight) {
        HapticWeight.WHISPER -> 0.68f
        HapticWeight.CRISP -> 1.00f
        HapticWeight.HEAVY -> 1.35f
        HapticWeight.OFF -> 0f
    }

    fun sparklineColor(isDark: Boolean): Color = config.sparklineAccent.resolve(isDark)

    val estimatedSettleMs: Int
        get() {
            val omega = sqrt(liquidStiffness.toDouble())
            val zeta = liquidDamping.toDouble().coerceAtLeast(0.40)
            val rawSec = 3.8 / (zeta * omega)
            return ((rawSec * 1000.0) / config.speedScale.toDouble()).roundToInt().coerceIn(120, 650)
        }
}
