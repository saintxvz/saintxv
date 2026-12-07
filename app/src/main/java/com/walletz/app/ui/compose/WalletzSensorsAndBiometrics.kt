package com.walletz.app.ui.compose

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.sqrt

/**
 * Menghasilkan pergeseran cahaya specular (-1f..1f) berdasarkan kemiringan perangkat (gyro/accelerometer)
 * untuk efek optik Liquid Glass ala iOS 26. Otomatis nonaktif saat Reduce Motion atau saat app pause.
 */
@Composable
fun rememberTiltLightShift(): State<Float> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shift = remember { mutableFloatStateOf(0f) }

    DisposableEffect(context, lifecycleOwner, WalletzMotion.isReduced) {
        if (WalletzMotion.isReduced) {
            shift.floatValue = 0f
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose { }
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var filtered = 0f
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val raw = if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    (orientation[2] / 0.65f).coerceIn(-1f, 1f)
                } else {
                    (-event.values[0] / 5.5f).coerceIn(-1f, 1f)
                }
                filtered += (raw - filtered) * 0.14f
                if (kotlin.math.abs(filtered - shift.floatValue) > 0.008f) {
                    shift.floatValue = filtered
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }
    return shift
}

/**
 * Autentikasi biometrik native Android (API 28+, minSdk 33) untuk membuka sensor saldo.
 * Bila perangkat belum mendaftarkan biometrik/kunci layar, langsung membuka saldo tanpa hambatan.
 */
fun authenticatePrivacyUnlock(
    context: Context,
    title: String,
    subtitle: String,
    cancelText: String,
    onUnlocked: () -> Unit,
) {
    val bm = context.getSystemService(BiometricManager::class.java)
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
    val canAuth = bm?.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    if (!canAuth) {
        onUnlocked()
        return
    }
    runCatching {
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .setNegativeButton(cancelText, context.mainExecutor) { _, _ -> }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onUnlocked()
                }
            }
        )
    }.onFailure {
        onUnlocked()
    }
}


/**
 * Detektor goyangan ringan (Shake-to-Hide Saldo) 100% lokal berbasis akselerometer.
 * Lifecycle-aware: otomatis berhenti mendengarkan saat aplikasi di-pause sehingga hemat baterai.
 */
@Composable
fun RememberShakeDetector(
    enabled: Boolean = true,
    onShake: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnShake = rememberUpdatedState(onShake)

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accel == null) return@DisposableEffect onDispose { }

        var lastShakeMs = 0L
        var registered = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values[0] / SensorManager.GRAVITY_EARTH
                val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                val gz = event.values[2] / SensorManager.GRAVITY_EARTH
                val gForce = sqrt(gx * gx + gy * gy + gz * gz)
                if (gForce > 2.45f) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeMs > 1_100L) {
                        lastShakeMs = now
                        latestOnShake.value()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }
}
