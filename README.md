<div align="center">

<h1>WALLETZ</h1>

<p><strong>Zero cloud. Zero accounts. Pure OLED monochrome personal finance.</strong></p>

<p><em>Buku kas multi-pocket Android yang offline-first, dibangun dengan Kotlin, Jetpack Compose, Room (SQLite), dan MVVM. Dirancang untuk pencatatan harian yang cepat tanpa server eksternal maupun API bank pihak ketiga.</em></p>

<p>
  <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%E2%80%9335)-000000?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.0-000000?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-000000?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Database-Room%20v4%20(SQLite)-000000?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room SQLite v4" />
  <img src="https://img.shields.io/badge/Network-100%25%20Offline-000000?style=for-the-badge&logo=airplane&logoColor=white" alt="100% Offline" />
  <img src="https://img.shields.io/badge/License-MIT-000000?style=for-the-badge&logo=opensourceinitiative&logoColor=white" alt="MIT License" />
</p>

<p>
  <a href="https://github.com/foreversaint2/Walletz/releases">
    <img src="https://img.shields.io/badge/Download_APK-GitHub_Releases-FFFFFF?style=for-the-badge&logo=github&logoColor=000000" alt="Download APK from Releases" />
  </a>
</p>

</div>

---

## Tampilan

<div align="center">
  <table>
    <tr>
      <td align="center"><strong>Dashboard</strong></td>
      <td align="center"><strong>Catat & Transfer</strong></td>
      <td align="center"><strong>Kebutuhan</strong></td>
      <td align="center"><strong>Statistik</strong></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/dashboard.png" width="200" alt="Dashboard Multi-Pocket" /></td>
      <td><img src="docs/screenshots/transaction.png" width="200" alt="Sheet Transaksi dan Transfer" /></td>
      <td><img src="docs/screenshots/needs.png" width="200" alt="Daftar Kebutuhan dan Wishlist" /></td>
      <td><img src="docs/screenshots/stats.png" width="200" alt="Grafik Donat Pengeluaran" /></td>
    </tr>
  </table>
</div>

> *Catatan pengambilan screenshot: Karena layar dilindungi `FLAG_SECURE`, ambil tangkapan layar via ADB (`adb exec-out screencap -p > dashboard.png`) dan simpan ke folder `docs/screenshots/`.*

---

## Kenapa Walletz?

Kebanyakan aplikasi keuangan pribadi menyembunyikan pencatatan harian di balik sign-up wajib, cloud sync, paywall langganan, dan grafik yang ramai. **Walletz** menjaga semuanya tetap lokal dan minimal:

* **100% Offline & Tanpa Akun**: Tidak ada permission `INTERNET` di `AndroidManifest.xml`, tanpa telemetry, dan tanpa login. Semua catatan tersimpan di SQLite pada perangkatmu.
* **Pitch-Black OLED Monochrome UI**: Antarmuka hitam-putih kontras tinggi (`#000000` / `#FFFFFF`) dengan permukaan bertingkat yang halus, font Inter, dan angka tabular supaya digit tidak bergeser saat berubah.
* **Multi-Pocket Tanpa Tautan Bank**: Pantau total saldo bersih sekaligus pocket **Tunai**, **ShopeePay**, dan **OVO** secara manual, lengkap dengan ikon vektor monokrom.

---

## Fitur Utama

| Fitur | Detail |
| :--- | :--- |
| **Dashboard Multi-Pocket** | Menampilkan saldo bersih, pemasukan, dan pengeluaran secara real-time. Mendukung filter per pocket, tipe, kategori, serta periode (**Kumulatif**, **Bulan Ini**, atau **Tanggal Tertentu**), dilengkapi **Mode Privasi** untuk menyembunyikan nominal dengan satu ketukan. |
| **Transfer Antar Pocket** | Memindahkan saldo antar pocket (misalnya `Tunai` → `ShopeePay`) secara atomik sebagai pasangan catatan keluar dan masuk tanpa menggelembungkan total pemasukan maupun pengeluaran. |
| **Penyesuaian Saldo per Pocket** | Masukkan saldo asli tiap pocket di **Sesuaikan Saldo Manual**; Walletz menghitung selisihnya dan mencatat entri `Penyesuaian` otomatis yang dikecualikan dari statistik pengeluaran. |
| **Transaksi Berulang** | Jadwalkan pemasukan atau pengeluaran rutin (`Harian`, `Mingguan`, `Bulanan`) per pocket dengan tanggal jatuh tempo akhir bulan yang tetap terjaga (31 Jan → 28/29 Feb → 31 Mar). Jadwal yang jatuh tempo diproses otomatis setiap aplikasi dibuka atau dilanjutkan. |
| **Kebutuhan & Wishlist** | Tab khusus untuk mencatat estimasi biaya belanja. Satu ketukan mengubah kebutuhan menjadi pengeluaran di pocket pilihan dengan relasi dua arah ke transaksinya, plus **Undo** lewat snackbar. |
| **Ringkasan Pengeluaran** | Grafik donat interaktif dan rincian kategori yang diurutkan berdasarkan total Rupiah dan persentase. Entri `Penyesuaian` dan `Transfer` tidak ikut dihitung. |
| **Tutup Bulan & Reset Terjaga** | **Tutup Bulan** membuat cadangan CSV otomatis, lalu merangkum transaksi bulan berjalan menjadi satu entri `Saldo Awal Bulan (<Pocket>)` untuk tiap pocket yang saldonya tidak nol. **Reset Bulan Ini** menghapus transaksi bulan berjalan hanya setelah cadangan otomatis dibuat dan konfirmasi mengetik `RESET`, serta masih bisa di-Undo. |
| **Ekspor & Impor CSV** | Satu file CSV berisi seluruh data transaksi, kebutuhan, dan jadwal berulang (UTF-8 dengan BOM). Impor menampilkan pratinjau data, melewati baris yang tidak valid, memetakan ulang ID agar relasi kebutuhan dan pasangan transfer tetap utuh, serta kompatibel dengan format CSV versi lama. |
| **Cadangan Otomatis Internal** | Menyimpan hingga 10 berkas cadangan CSV terbaru secara lokal sebelum operasi Tutup Bulan atau Reset Bulan, yang dapat diekspor kapan saja lewat menu **Kelola / Ekspor Cadangan Otomatis**. |

---

## Rasa & Animasi

Antarmuka dibangun dengan Jetpack Compose dan satu aturan gerak yang konsisten (`WalletzMotion`):

* **Press feedback**: tombol dan kartu mengecil sedikit lalu membal kembali, dengan overlay terang tipis saat ditekan.
* **Odometer**: angka saldo berguling per digit saat berubah.
* **Swipe-to-delete**: ikon hapus membesar saat melewati ambang, disertai haptic.
* **Blur latar**: saat sheet, dialog, menu, atau date picker terbuka, layar di belakangnya di-blur (`RenderEffect`) di **Android 12+ (API 31+)**. Di Android 11 ke bawah, layar mengecil dan meredup sebagai gantinya. Radius dan tingkat dim bisa disetel di `WalletzBlur.kt`.
* **Haptic**: memakai `View.performHapticFeedback` tanpa flag override, sehingga mengikuti pengaturan *touch feedback* di HP. Kuat-lemahnya getaran tiap konstanta ditentukan firmware, jadi bisa berbeda antar merek.

---

## Instalasi

1. Buka halaman [**Releases**](https://github.com/foreversaint2/Walletz/releases) dan unduh berkas `.apk` versi terbaru.
2. Buka berkas APK yang telah diunduh dan izinkan instalasi dari sumber tidak dikenal (*Install unknown apps*) jika diminta oleh sistem Android.
3. Jika muncul peringatan Google Play Protect karena APK ditandatangani secara mandiri tanpa publikasi Play Store, pilih **Tetap instal** (*Install anyway*). Aplikasi ini berjalan 100% offline tanpa izin akses jaringan apa pun.

---

## Tech Stack & Konfigurasi Build

<div align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-000000?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/AGP-8.6.1-000000?style=flat-square&logo=android&logoColor=white" alt="AGP 8.6.1" />
  <img src="https://img.shields.io/badge/Gradle-8.7-000000?style=flat-square&logo=gradle&logoColor=white" alt="Gradle 8.7" />
  <img src="https://img.shields.io/badge/Compose%20BOM-2024.09.03-000000?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose BOM 2024.09.03" />
  <img src="https://img.shields.io/badge/Room-2.6.1%20(Database%20v4)-000000?style=flat-square&logo=sqlite&logoColor=white" alt="Room 2.6.1" />
  <img src="https://img.shields.io/badge/KSP-2.0.21--1.0.25-000000?style=flat-square&logo=kotlin&logoColor=white" alt="KSP" />
  <img src="https://img.shields.io/badge/Robolectric-4.13-000000?style=flat-square&logo=junit5&logoColor=white" alt="Robolectric 4.13" />
</div>

<br />

* **SDK:** `minSdk = 24` (Android 7.0) · `compileSdk = 35` · `targetSdk = 35` (Android 15) · JVM `17`
* **Arsitektur:** Single-Activity MVVM. `MainActivity` menampung Compose; `WalletzViewModel` mengekspos `StateFlow` untuk state dan `SharedFlow` untuk event sekali pakai (pesan, Undo). Data lewat `WalletzRepository` ke Room (`WalletzDatabase` v4, migrasi non-destruktif `v1 → v2 → v3 → v4`).
* **UI:** Jetpack Compose + Material 3, tema monokrom kustom, font Inter (lisensi di `third_party/`), dan vector drawable.
* **Performa:** Baseline profile (`app/src/main/baseline-prof.txt`) dipasang lewat `profileinstaller`. Template generator ada di `baselineprofile/` (belum aktif).
* **Release build:** R8 (`isMinifyEnabled` + `isShrinkResources`). Jika variabel lingkungan keystore tidak ada, build release otomatis memakai debug signing.

### Struktur Project

```text
app/src/
├── main/
│   ├── AndroidManifest.xml                  # Launcher activity (tanpa permission network)
│   ├── baseline-prof.txt                    # Baseline profile untuk cold start & scroll
│   ├── java/com/walletz/app/
│   │   ├── MainActivity.kt                  # Entry point: edge-to-edge, FLAG_SECURE, setContent
│   │   ├── data/
│   │   │   ├── CategoryCatalog.kt           # Pocket (Tunai, ShopeePay, OVO) & kategori transaksi
│   │   │   ├── WalletzDatabase.kt           # Room v4 & migrasi (1->2, 2->3, 3->4)
│   │   │   ├── WalletzRepository.kt         # Operasi DAO atomik
│   │   │   ├── dao/WalletzDao.kt            # Query Flow reaktif & mutasi @Transaction
│   │   │   └── entity/                      # TransactionEntity, NeedEntity, RecurringRuleEntity
│   │   ├── ui/
│   │   │   ├── WalletzViewModel.kt          # State, filter, CSV, auto-backup, tutup/reset bulan
│   │   │   ├── compose/
│   │   │   │   ├── MainScreen.kt            # Dashboard, daftar transaksi & kebutuhan, header
│   │   │   │   ├── SheetsAndDialogs.kt      # Sheet transaksi/kebutuhan/saldo/berulang/statistik & dialog konfirmasi
│   │   │   │   ├── WalletzComponents.kt     # Komponen bersama: press scale, odometer, field, dropdown
│   │   │   │   ├── DonutChart.kt            # Grafik donat ringkasan pengeluaran
│   │   │   │   ├── HeaderCollapse.kt        # Perilaku header saat scroll
│   │   │   │   ├── WalletzMotion.kt         # Aturan durasi & easing gerak
│   │   │   │   ├── WalletzHaptics.kt        # Haptic untuk Compose
│   │   │   │   └── WalletzBlur.kt           # Blur latar (API 31+) & fallback
│   │   │   └── theme/Theme.kt               # Warna monokrom, tipografi Inter, tema Material
│   │   └── util/
│   │       ├── BalanceCalculator.kt         # Saldo net/per pocket, selisih penyesuaian, rincian kategori
│   │       ├── CsvBackupUtils.kt            # Serializer/parser CSV multi-section & sanitasi formula
│   │       ├── CurrencyUtils.kt             # Format Rupiah & parsing input aman overflow
│   │       ├── DateSyncUtils.kt             # Batas hari/bulan, parser timestamp ketat, anchor-day
│   │       └── HapticUtils.kt               # Pemetaan jenis haptic ke konstanta Android
│   └── res/                                 # Warna, tema, font Inter, ikon vektor, aturan backup
└── test/java/com/walletz/app/
    ├── BalanceAndCsvTest.kt                 # Ringkasan saldo, transfer, penyesuaian & round-trip CSV
    ├── CurrencyUtilsTest.kt                 # Format Rupiah & parsing desimal/overflow
    ├── DateSyncUtilsTest.kt                 # Batas periode, anchor-day tahun kabisat & timestamp ketat
    ├── HapticUtilsTest.kt                   # Pemetaan konstanta & flag haptic
    └── WalletzDatabaseMigrationAndDaoTest.kt # Migrasi Room v1->v4, transfer atomik, remap & recurring
```

---

## Privasi & Keamanan Data

* **Tanpa Akses Jaringan:** Aplikasi tidak meminta permission internet. Data hanya keluar dari perangkat jika kamu sendiri mengekspor CSV lewat Storage Access Framework.
* **Layar Terlindungi:** `MainActivity` dan semua sheet/dialog memakai `FLAG_SECURE`, sehingga screenshot, perekaman layar, dan pratinjau di layar *recent apps* diblokir.
* **Dikecualikan dari Cloud Backup:** `backup_rules.xml` dan `data_extraction_rules.xml` mengecualikan `walletz.db`, `walletz.db-shm`, dan `walletz.db-wal` dari backup cloud, namun transfer langsung antar perangkat tetap diizinkan.
* **Mitigasi CSV Formula Injection:** Sel yang diawali `=`, `+`, `-`, `@`, tab, atau carriage return diberi awalan `'` saat ekspor dan dikembalikan saat impor.
* **Perlu Diingat:** File CSV hasil ekspor berisi data dalam bentuk teks biasa. Simpan di tempat yang aman.

---

## Build dari Source

Butuh JDK 17 dan Android SDK 35.

```bash
# Unit test (termasuk test migrasi Room, berbasis Robolectric)
./gradlew testDebugUnitTest

# APK debug dan release
./gradlew assembleDebug assembleRelease
```

Untuk release yang ditandatangani sendiri, set variabel lingkungan `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` sebelum menjalankan `assembleRelease`.

---

## Lisensi

Didistribusikan di bawah **MIT License**. Lihat [`LICENSE`](LICENSE) untuk detailnya.
