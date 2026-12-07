package com.walletz.app.ui.compose

/**
 * Posisi scroll target agar chip [chipLeft]..[chipRight] (koordinat konten) terlihat penuh di dalam
 * viewport selebar [viewport], dengan jarak [margin] dari tepi. Bila chip sudah terlihat, posisi
 * scroll tidak berubah. Hasil dibatasi ke 0..[maxScroll].
 */
internal fun chipScrollTarget(
    chipLeft: Int,
    chipRight: Int,
    scrollValue: Int,
    viewport: Int,
    maxScroll: Int,
    margin: Int
): Int {
    if (viewport <= 0) return scrollValue
    val left = chipLeft - margin
    val right = chipRight + margin
    val target = when {
        // Chip lebih lebar dari viewport: rata kiri.
        right - left >= viewport -> left
        left < scrollValue -> left
        right > scrollValue + viewport -> right - viewport
        else -> scrollValue
    }
    return target.coerceIn(0, maxScroll.coerceAtLeast(0))
}

/**
 * Menandai item yang ditambah SETELAH daftar pertama (non-kosong) tampil. Item awal tidak pernah
 * dianggap baru, jadi tidak ikut animasi muncul (cascade masuk sudah ditangani `isEntered`).
 * Dihitung sinkron saat komposisi, sehingga item baru bisa mulai dari alpha 0 pada frame pertamanya.
 */
internal class NewItemTracker<T> {
    private val seen = HashSet<T>()
    private var seeded = false

    /** Panggil di awal tiap komposisi dengan daftar id saat ini. */
    fun onList(ids: Collection<T>) {
        if (!seeded && ids.isNotEmpty()) {
            seen.addAll(ids)
            seeded = true
        }
    }

    /** true tepat sekali untuk id yang baru muncul setelah daftar awal. */
    fun claimNew(id: T): Boolean = seeded && seen.add(id)
}
