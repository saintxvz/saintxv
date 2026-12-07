package com.walletz.app.ui.compose

/**
 * Aturan routing pesan sukses/gagal di layar utama.
 *
 * Snackbar hidup di Scaffold layar utama, sedangkan ModalBottomSheet, Dialog, dan menu popup adalah
 * window terpisah yang selalu berada di atasnya. Pesan snackbar yang tiba saat salah satunya terbuka
 * akan tampil di balik window itu dan ikut terkena blur. Jadi:
 * - ada overlay berbasis window yang terbuka: pakai Toast sistem (selalu terlihat);
 * - tidak ada: pakai snackbar glass.
 */
internal fun shouldUseSnackbar(isWindowOverlayOpen: Boolean): Boolean = !isWindowOverlayOpen
