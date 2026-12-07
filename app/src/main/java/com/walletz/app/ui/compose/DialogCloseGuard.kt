package com.walletz.app.ui.compose

/**
 * Logika murni penutupan dialog glass: hanya satu permintaan tutup yang diterima, sisanya diabaikan.
 * Dipisah dari Compose supaya bisa di-unit-test. Hanya dipakai dari main thread.
 *
 * Alur: [tryClose] dipanggil saat pengguna menekan tombol, Back, atau tap di luar. Bila berhasil,
 * dialog memainkan animasi keluar, lalu pemanggil mengambil [takeAfter] dan menjalankannya setelah
 * `onDismiss` asli dipanggil (dipakai export: picker file baru muncul setelah dialog tertutup).
 */
internal class DialogCloseGuard {
    var isClosing: Boolean = false
        private set

    private var after: (() -> Unit)? = null

    /** @return true bila ini permintaan tutup pertama; false bila dialog sudah dalam proses tutup. */
    fun tryClose(afterClose: (() -> Unit)? = null): Boolean {
        if (isClosing) return false
        isClosing = true
        after = afterClose
        return true
    }

    /** Ambil aksi "setelah tutup" tepat sekali, lalu kosongkan. */
    fun takeAfter(): (() -> Unit)? {
        val a = after
        after = null
        return a
    }
}
