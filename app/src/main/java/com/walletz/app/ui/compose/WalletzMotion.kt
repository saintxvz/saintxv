package com.walletz.app.ui.compose

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutQuart
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.hig.MotionLabStore
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalContext

/**
 * Kurva gerak Liquid Glass Walletz (diturunkan dari parameter spring iOS 26: k = (2*pi / T)^2):
 * - pop():   T ~ 0.29s, zeta = 0.65 (overshoot ~6.8%) -> kenyal untuk tombol, centang, dan popover.
 * - glide(): T ~ 0.31s, zeta = 0.76 (overshoot ~2.5%) -> halus mengalir untuk pill segmen & pager.
 * - size():  T ~ 0.30s, zeta = 0.92 (hampir critically damped) -> aman untuk tinggi/lebar kontainer.
 * - Reduce Motion: mengikuti ANIMATOR_DURATION_SCALE sistem Android; bila 0x semua helper mengembalikan [snap].
 */
object WalletzMotion {
    const val ENTER_MS = 230
    const val EXIT_MS = 145
    const val COLOR_MS = 180

    /** Shared flow curve for cascade and readable statistic animations. */
    val FlowEasing = CubicBezierEasing(0.30f, 0.60f, 0.20f, 1f)

    private val animatorScaleState = mutableFloatStateOf(1f)

    /** Skala animasi sistem. 1f = normal, 0f = animasi dimatikan. */
    val animatorScale: Float get() = animatorScaleState.floatValue

    /** true bila animasi dimatikan di pengaturan sistem (skala 0). */
    val isReduced: Boolean get() = animatorScale <= 0f

    internal fun updateAnimatorScale(raw: Float) {
        animatorScaleState.floatValue = if (raw.isNaN() || raw < 0f) 1f else raw
    }

    /** Baca skala animator sistem saat ini. Aman dipanggil dari mana saja. */
    fun syncFrom(context: Context) {
        updateAnimatorScale(readSystemAnimatorScale(context))
    }

    private fun readSystemAnimatorScale(context: Context): Float =
        Settings.Global.getFloat(
            context.applicationContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )

    internal fun registerSystemObserver(context: Context): () -> Unit {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                syncFrom(appContext)
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer
        )
        return { resolver.unregisterContentObserver(observer) }
    }

    fun ms(base: Int): Int = MotionLabStore.scaleDuration(base)

    fun damping(base: Float, bouncy: Boolean = true): Float =
        if (bouncy) MotionLabStore.bouncyDamping else base

    fun stiff(base: Float): Float = MotionLabStore.liquidStiffness

    fun <T> enter(durationMs: Int = ENTER_MS, delayMs: Int = 0): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            tween(durationMillis = ms(durationMs), delayMillis = ms(delayMs), easing = EaseOutQuart)
        }

    fun <T> flow(durationMs: Int, delayMs: Int = 0): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            tween(durationMillis = ms(durationMs), delayMillis = ms(delayMs), easing = FlowEasing)
        }

    fun <T> exit(durationMs: Int = EXIT_MS): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            tween(durationMillis = ms(durationMs), easing = FastOutSlowInEasing)
        }

    fun <T> color(durationMs: Int = COLOR_MS): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            tween(durationMillis = ms(durationMs), easing = EaseInOutCubic)
        }

    /** Spring silky ala iOS untuk geser pager / pill segmen (halus tanpa sentakan). */
    fun <T> glide(): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            HigMotion.smooth()
        }

    /** Spring halus untuk transisi struktural (T ~ 0.32s, zeta = 0.92). */
    fun <T> headerSnap(): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            HigMotion.snappy()
        }

    /** Spring hampir tanpa pantulan untuk perubahan ukuran kontainer / kapsul (T ~ 0.30s, zeta = 0.92). */
    fun <T> size(): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            HigMotion.smooth()
        }

    /** Spring kenyal Liquid Glass untuk lepas tombol, centang, dan popover (T ~ 0.29s, zeta = 0.65). */
    fun <T> pop(): FiniteAnimationSpec<T> =
        if (isReduced) {
            snap()
        } else {
            HigMotion.bouncyPress()
        }
}

@Composable
fun ObserveAnimatorDurationScale() {
    val context = LocalContext.current
    DisposableEffect(context) {
        WalletzMotion.syncFrom(context)
        val unregister = WalletzMotion.registerSystemObserver(context)
        onDispose(unregister)
    }
}
