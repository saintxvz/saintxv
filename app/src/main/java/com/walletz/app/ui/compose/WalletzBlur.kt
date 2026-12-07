package com.walletz.app.ui.compose

import android.content.Context
import android.view.ViewParent
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.walletz.app.ui.hig.HigRadius
import com.walletz.app.ui.theme.WalletzColors

/**
 * Blur latar belakang saat sheet / dialog / menu terbuka.
 *
 * - Android 12+ (API 31+): layar di belakang di-blur dengan RenderEffect. Scrim dan dim window
 *   dibuat lebih tipis supaya blur-nya benar-benar kelihatan (scrim pekat menutupi blur).
 * - Android 11 ke bawah: RenderEffect tidak ada, jadi pemanggil memakai fallback lama
 *   (layar mengecil + meredup) dan scrim tetap pekat.
 *
 * Semua angka blur ada di sini supaya gampang disetel di satu tempat.
 */
object WalletzBlur {

    /**
     * Blur benar-benar dipakai saat pengguna tidak mematikan animasi di sistem (minSdk 33 sudah
     * mendukung RenderEffect secara penuh). Saat animasi dimatikan ([WalletzMotion.isReduced]) blur
     * dilewati dan semua overlay memakai fallback redup + mengecil.
     * Satu-satunya pintu keputusan: scrim, dim, dan radius semua mengikuti ini.
     */
    val isActive: Boolean
        get() = !WalletzMotion.isReduced

    /** Radius blur layar utama saat overlay terbuka penuh (dalam dp). */
    const val SCREEN_RADIUS_DP = 12f

    /** Radius blur isi sheet saat date picker terbuka di atasnya (dalam dp). */
    const val SHEET_RADIUS_DP = 6f

    /** Redup layar utama saat overlay terbuka (alpha turun sebesar ini x progress), mode blur. */
    private const val SCREEN_DROP_BLUR = 0.04f

    /** Redup isi sheet saat picker terbuka di atasnya. Tipis di mode blur, karena blur + dim picker sudah memisahkan fokus. */
    private const val SHEET_DROP_BLUR = 0.15f
    private const val SHEET_DROP_FALLBACK = 0.40f

    /** Fallback layar utama (tanpa blur): mengecil sedikit dan meredup. */
    private const val SCREEN_SHRINK_FALLBACK = 0.03f
    private const val SCREEN_DROP_FALLBACK = 0.20f

    internal val sheetContentDrop: Float
        get() = if (isActive) SHEET_DROP_BLUR else SHEET_DROP_FALLBACK

    internal val screenDrop: Float
        get() = if (isActive) SCREEN_DROP_BLUR else SCREEN_DROP_FALLBACK

    internal val screenShrink: Float
        get() = if (isActive) 0f else SCREEN_SHRINK_FALLBACK

    /** Scrim ModalBottomSheet. Lebih tipis saat blur aktif agar blur terlihat. */
    val scrimColor: Color
        get() = WalletzColors.MonoBlack.copy(alpha = if (isActive) 0.26f else 0.36f)

    /** Dim window dialog (AlertDialog, DatePickerDialog). Lebih tipis saat blur aktif. */
    val dialogDimAmount: Float
        get() = if (isActive) 0.40f else 0.60f

    /**
     * Dim picker native (tanggal/jam) yang muncul DI ATAS sheet yang sudah ber-scrim dan ber-blur:
     * dibuat lebih tipis supaya tiga lapis redup tidak menumpuk jadi "berkabut".
     */
    val pickerOverSheetDimAmount: Float
        get() = if (isActive) 0.25f else 0.60f
}

/**
 * Pasang blur ke layer ini sebesar [progress] (0..1) x [maxRadiusDp].
 * Dipanggil di dalam blok graphicsLayer { }. Tidak berbuat apa-apa di Android 11 ke bawah
 * atau saat radius praktis nol (efek dilepas, jadi tidak ada ongkos render saat idle).
 */
fun GraphicsLayerScope.applyBackdropBlur(progress: Float, maxRadiusDp: Float) {
    if (!WalletzBlur.isActive) return
    val radiusPx = progress.coerceIn(0f, 1f) * maxRadiusDp * density
    renderEffect = if (radiusPx >= 0.5f) {
        // glass:ok text-transition blur for splash and privacy mask (not a glass surface)
        BlurEffect(radiusX = radiusPx, radiusY = radiusPx, edgeTreatment = TileMode.Clamp)
    } else {
        null
    }
}

/**
 * Efek layar utama di belakang overlay, mengikuti perilaku iOS (tanpa blur):
 * - Semua overlay ([progress]): redup tipis.
 * - Hanya sheet ([sheetProgress], dari SheetPresentationState): layar mengecil ke skala 0.92 dengan sudut
 *   membulat seperti page sheet iOS, menempel pada posisi sheet. Dialog dan menu tidak mengecilkan layar.
 */
fun GraphicsLayerScope.applyScreenBackdrop(progress: Float, sheetProgress: Float = 0f) {
    val s = sheetProgress.coerceIn(0f, 1f)
    val shrink = 1f - (0.06f * s)
    transformOrigin = TransformOrigin(0.5f, 1.0f)
    scaleX = shrink
    scaleY = shrink
    alpha = 1f
    if (s > 0.005f) {
        shape = RoundedCornerShape(HigRadius.BackCard * s)
        clip = true
    } else {
        clip = false
    }
}

/**
 * Efek isi sheet saat dialog/picker tampil di atasnya: blur ringan + redup tipis.
 * Dipakai oleh isi sheet dan drag handle-nya agar keduanya selalu seragam.
 */
fun GraphicsLayerScope.applySheetBackdrop(progress: Float) {
    val d = progress.coerceIn(0f, 1f)
    applyBackdropBlur(progress = d, maxRadiusDp = WalletzBlur.SHEET_RADIUS_DP)
    alpha = 1f - WalletzBlur.sheetContentDrop * d
}

/**
 * Panggil di dalam konten dialog (mis. di slot `title` AlertDialog). Menipiskan dim bawaan
 * window dialog di API 31+ supaya blur layar di belakangnya tetap terlihat.
 * Tidak ada efek di Android 11 ke bawah.
 */
@Composable
fun WalletzDialogDim() {
    if (!WalletzBlur.isActive) return
    val view = LocalView.current
    SideEffect {
        var provider = view as? DialogWindowProvider
        var parent: ViewParent? = view.parent
        while (provider == null && parent != null) {
            provider = parent as? DialogWindowProvider
            parent = parent.parent
        }
        provider?.window?.setDimAmount(WalletzBlur.dialogDimAmount)
    }
}

/**
 * Context untuk dialog native (DatePickerDialog, TimePickerDialog). Berisi Activity (punya window token)
 * dengan locale aplikasi. LocalContext TIDAK boleh dipakai untuk dialog native karena itu configuration
 * context tanpa window token, sehingga show() melempar BadTokenException (force close).
 */
val LocalDialogContext = staticCompositionLocalOf<Context?> { null }

@Composable
fun rememberDialogContext(): Context = LocalDialogContext.current ?: LocalContext.current

/**
 * Versi beranimasi dari [WalletzDialogDim]: dim window dialog mengikuti [progress] (0..1) dari
 * animasi masuk/keluar dialog, jadi dim tidak hilang mendadak saat window dilepas.
 * [progress] dibaca di luar komposisi (snapshotFlow), jadi tidak ada recomposition per frame.
 * Tidak ada efek di Android 11 ke bawah, sama seperti [WalletzDialogDim].
 */
@Composable
fun WalletzDialogDim(progress: () -> Float) {
    if (!WalletzBlur.isActive) return
    val view = LocalView.current
    val currentProgress = rememberUpdatedState(progress)
    fun apply(value: Float) {
        var provider = view as? DialogWindowProvider
        var parent: ViewParent? = view.parent
        while (provider == null && parent != null) {
            provider = parent as? DialogWindowProvider
            parent = parent.parent
        }
        provider?.window?.setDimAmount(WalletzBlur.dialogDimAmount * value.coerceIn(0f, 1f))
    }
    // Nilai awal dipasang sinkron supaya tidak ada kedip dim bawaan window pada frame pertama.
    SideEffect { apply(currentProgress.value()) }
    LaunchedEffect(view) {
        snapshotFlow { currentProgress.value() }.collect { apply(it) }
    }
}
