<div align="center">

<h1>WALLETZ</h1>

<p><strong>Zero cloud. Zero accounts. Pure OLED monochrome personal finance.</strong></p>

<p><em>Buku kas multi-pocket Android yang offline-first, dibangun dengan Kotlin, Jetpack Compose, dan Room (SQLite). Dibuat untuk pencatatan harian yang cepat tanpa server, tanpa akun, dan tanpa API bank.</em></p>

<p>
  <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%E2%80%9335)-000000?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android 7.0+" />
  <img src="https://img.shields.io/badge/Language-Kotlin%202.0-000000?style=for-the-badge&logo=kotlin&logoColor=white" alt="Language Kotlin" />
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

## Kenapa Walletz?

Banyak aplikasi keuangan pribadi mewajibkan sign-up, cloud sync, atau langganan hanya untuk mencatat pengeluaran harian. **Walletz** menjaga semuanya lokal dan minimal:

* **100% Offline & Tanpa Akun.** `AndroidManifest.xml` tidak mendeklarasikan permission `INTERNET`. Tidak ada telemetry dan tidak ada login. Semua catatan tersimpan di SQLite pada perangkatmu.
* **Antarmuka OLED Monokrom dengan Aksen Hemat.** Latar `#000000` dengan teks `#FFFFFF` dan permukaan abu-abu bertingkat (`#0D0D0D` sampai `#2E2E2E`). Warna hanya muncul untuk arah uang (pemasukan hijau, pengeluaran merah), grafik, identitas tiap pocket, dan aksi destruktif (swipe hapus, Reset Bulan), selalu disertai teks, tanda `+`/`-`, atau ikon. Di Android 12+ (API 31+), layar di belakang sheet atau dialog di-blur dengan `RenderEffect`.
* **Multi-Pocket Manual.** Saldo **Tunai**, **ShopeePay**, dan **OVO** dicatat sendiri, tanpa tautan ke aplikasi atau rekening apa pun.
* **Cepat Dipakai.** Nominal cepat saat input, swipe untuk hapus dengan **Undo**, dan haptic feedback yang mengikuti pengaturan sistem.

---

## Fitur Utama

| Fitur | Detail |
| :--- | :--- |
| **Dashboard Multi-Pocket** | Menampilkan **Saldo Tercatat**, **Pemasukan**, dan **Pengeluaran**, ditambah bar komposisi saldo per pocket yang diwarnai sesuai identitas tiap pocket. Pemasukan dan pengeluaran dibedakan warna hijau dan merah. Data bisa difilter per pocket, tipe, dan kategori, dengan cakupan periode **Kumulatif**, **Bulan Ini**, atau **Tanggal Tertentu** lewat `DatePickerDialog`. Pilihan filter bertahan saat proses app dimatikan sistem (`SavedStateHandle`). |
| **Sembunyikan Saldo** | Satu tap pada ikon mata mengganti semua nominal saldo dengan `Rp ••••••`. Pilihan ini disimpan di `SharedPreferences` privat. |
| **Transfer Antar-Pocket** | Transfer (mis. `Tunai` → `ShopeePay`) membuat sepasang catatan keluar/masuk yang terhubung lewat `transfer_group_id` dalam satu transaksi database. Transfer hanya menggeser saldo antar pocket dan tidak menambah total Pemasukan maupun Pengeluaran. |
| **Penyesuaian Saldo** | Di **Sesuaikan Saldo**, isi saldo aktual tiap pocket (boleh minus). Walletz menghitung selisihnya terhadap saldo tercatat dan menambahkan entri kategori `Penyesuaian`. Entri ini tidak dihitung sebagai Pemasukan atau Pengeluaran dan tidak muncul di statistik kategori. |
| **Transaksi Berulang** | Jadwal `DAILY`, `WEEKLY`, dan `MONTHLY` per pocket. Untuk jadwal bulanan, `anchorDay` dijaga di akhir bulan (31 Jan → 28/29 Feb → 31 Mar) sehingga tanggal tidak bergeser. Saat app dibuka atau dilanjutkan (`ON_RESUME`), semua jadwal yang terlewat dicatat sekaligus (catch-up), lengkap dengan tanggal jatuh temponya. Tombol **Catat** menjalankan satu jadwal secara manual. |
| **Kebutuhan (Needs)** | Daftar barang atau keperluan beserta estimasi biaya dan total yang belum terpenuhi. Menandai kebutuhan sebagai terpenuhi otomatis membuat pengeluaran terkait (ke pocket yang sedang difilter, atau `Tunai` bila tidak ada filter). Membuka kembali atau menghapus salah satunya melepas relasi ke yang lain, dan **Undo** tersedia setelah hapus. |
| **Ringkasan Pengeluaran** | Donut chart enam warna dan rincian per kategori, diurutkan menurut total Rupiah beserta persentasenya. Entri `Penyesuaian` dan `Transfer` tidak diikutkan. |
| **Tutup Bulan (Carry-Over)** | Membuat cadangan otomatis, menghapus transaksi bulan berjalan, lalu mencatat saldo bersih tiap pocket sebagai `Saldo Awal Bulan (<Pocket>)` agar saldo kumulatif tetap benar. |
| **Reset Bulan Ini** | Menghapus transaksi bulan berjalan setelah cadangan otomatis dibuat dan kamu mengetik `RESET`. Snackbar **Undo** tersedia untuk memulihkan data yang terhapus. |
| **Ekspor & Impor CSV** | Satu file berisi tiga bagian: `[TRANSACTIONS]`, `[NEEDS]`, dan `[RECURRING]`. Format UTF-8 dengan BOM, sel diamankan dari formula injection, timestamp divalidasi ketat, dan baris rusak dilewati lalu dilaporkan. Sebelum impor ada dialog konfirmasi berisi jumlah data. ID dipetakan ulang agar relasi Need dan pasangan transfer tetap utuh. CSV versi lama tanpa kolom pocket atau bagian `[RECURRING]` tetap bisa diimpor. |
| **Cadangan Otomatis Internal** | Snapshot CSV disimpan otomatis di penyimpanan privat app sebelum impor, tutup bulan, dan reset bulan. Maksimal 10 file terbaru disimpan. Menu **Kelola / Ekspor Cadangan Otomatis** memungkinkan kamu menyalinnya ke penyimpanan perangkat lewat Storage Access Framework. |

### Detail Pengalaman Pengguna

* Dua tab (**TRANSAKSI** dan **KEBUTUHAN**) bisa diganti dengan tap atau swipe horizontal, dan header ikut mengecil saat daftar di-scroll.
* Form tambah dan edit berupa bottom sheet yang meminta konfirmasi **Buang Perubahan?** bila ada isian yang belum disimpan.
* Input nominal memakai format Rupiah (titik sebagai pemisah ribuan) dengan parsing yang aman dari overflow.
* **Reduce Motion:** bila animasi dimatikan di pengaturan sistem (skala animator 0x), semua animasi Walletz langsung lompat ke keadaan akhir.
* Di Android 11 ke bawah, tempat `RenderEffect` tidak tersedia, layar di belakang overlay mengecil dan meredup sebagai pengganti blur.
* Seluruh teks antarmuka dan format tanggal memakai Bahasa Indonesia (`id-ID`).

### Sistem Warna

Walletz mengikuti aturan 90/10: sebagian besar layar tetap hitam, putih, dan abu-abu. Warna hanya dipakai untuk lima peran di bawah, dan tidak pernah berdiri sendiri. Selalu ada teks, tanda `+`/`-`, atau ikon di sampingnya (nama pocket, nama kategori, ikon panah), sehingga informasinya tetap terbaca oleh pengguna buta warna. Semua token ada di `WalletzColors` (`ui/theme/Theme.kt`).

| Peran | Token | Warna | Dipakai untuk |
| :--- | :--- | :--- | :--- |
| Pemasukan | `Income` | `#5FD3A0` | Nominal dan ikon pemasukan di kartu saldo dan baris transaksi |
| Pengeluaran | `Expense` | `#FF6B6B` | Nominal dan ikon pengeluaran di kartu saldo dan baris transaksi |
| Bahaya | `Danger` | `#FF5252` | Latar swipe-hapus, item menu **Reset Transaksi Bulan Ini**, dan tombol konfirmasi reset |
| Pocket | `PocketTunai` / `PocketShopeePay` / `PocketOvo` | `#D8C9A3` / `#FFA94D` / `#A78BFA` | Ikon pocket dan segmen bar komposisi saldo (bukan latar kartu) |
| Grafik | `DONUT_PALETTE` | `#6FA8DC` `#6FCFB5` `#E5C76B` `#E69A6B` `#A58BE0` `#D98BB3` | Donut chart dan bar per kategori, berurutan menurut peringkat kategori |

Transfer dan entri `Penyesuaian` sengaja tetap abu-abu netral agar tidak terbaca sebagai uang masuk atau keluar yang baru. Garis tepi kartu list (transaksi dan kebutuhan) memakai `MonoBorderSubtle` (`#1F1F1F`), lebih halus dari `MonoBorder` (`#2E2E2E`) yang dipakai kontrol interaktif seperti chip, pill pocket, dan field input.

---

## Tech Stack & Build Configuration

<div align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-000000?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/AGP-8.6.1-000000?style=flat-square&logo=android&logoColor=white" alt="AGP 8.6.1" />
  <img src="https://img.shields.io/badge/Gradle-8.7-000000?style=flat-square&logo=gradle&logoColor=white" alt="Gradle 8.7" />
  <img src="https://img.shields.io/badge/Compose%20BOM-2024.09.03-000000?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose BOM 2024.09.03" />
  <img src="https://img.shields.io/badge/Room-2.6.1%20(Schema%20v4)-000000?style=flat-square&logo=sqlite&logoColor=white" alt="Room 2.6.1" />
  <img src="https://img.shields.io/badge/KSP-2.0.21--1.0.25-000000?style=flat-square&logo=kotlin&logoColor=white" alt="KSP" />
  <img src="https://img.shields.io/badge/Robolectric-4.13-000000?style=flat-square&logo=junit5&logoColor=white" alt="Robolectric 4.13" />
</div>

<br />

* **Versi aplikasi:** `1.1.0` (`versionCode = 5`), `applicationId = com.walletz.app`
* **SDK:** `minSdk = 24` (Android 7.0) · `compileSdk = 35` · `targetSdk = 35` (Android 15) · JVM `17`
* **Arsitektur:** Single-Activity MVVM. `MainActivity` hanya memasang `WalletzAppScreen`, sedangkan `WalletzViewModel` menggabungkan Flow dari Room dan state filter menjadi satu `StateFlow<WalletzUiState>`. Event satu kali (toast, snackbar Undo) dikirim lewat `SharedFlow`. Akses data lewat `WalletzRepository` ke `WalletzDao`.
* **UI:** 100% Jetpack Compose dengan Material 3. Tidak ada layout XML, adapter, maupun `RecyclerView`. Font **Inter** disertakan sebagai resource, dan ikon memakai vector drawable monokrom.
* **Database:** Room v4 dengan migrasi non-destruktif `1 → 2 → 3 → 4` dan tiga tabel: `transactions`, `needs`, `recurring_rules`. Operasi yang menyentuh banyak baris (transfer, hapus + Undo, toggle Need, catch-up recurring, tutup bulan, impor) dijalankan sebagai `@Transaction` di DAO.
* **Performa:** `androidx.profileinstaller` dengan `baseline-prof.txt` manual untuk mempercepat cold start dan scroll pertama di build release.
* **Release build:** R8 dan `shrinkResources` aktif. Penandatanganan membaca environment variable `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD`. Bila tidak diisi, build release memakai debug key.

### Struktur Project

```text
Walletz/
├── app/src/
│   ├── main/
│   │   ├── AndroidManifest.xml                # Satu launcher activity, tanpa permission network
│   │   ├── baseline-prof.txt                  # Baseline profile manual
│   │   ├── java/com/walletz/app/
│   │   │   ├── MainActivity.kt                # Edge-to-edge, FLAG_SECURE, memasang WalletzAppScreen
│   │   │   ├── data/
│   │   │   │   ├── CategoryCatalog.kt         # Konstanta pocket, tipe transaksi & daftar kategori
│   │   │   │   ├── WalletzDatabase.kt         # Database Room v4 & migrasi 1->2, 2->3, 3->4
│   │   │   │   ├── WalletzRepository.kt       # Lapisan repository di atas DAO
│   │   │   │   ├── dao/WalletzDao.kt          # Query reaktif & operasi atomik @Transaction
│   │   │   │   └── entity/                    # TransactionEntity, NeedEntity, RecurringRuleEntity
│   │   │   ├── ui/
│   │   │   │   ├── WalletzViewModel.kt        # UiState, filter, CSV, cadangan otomatis, tutup/reset bulan
│   │   │   │   ├── theme/Theme.kt             # WalletzTheme, palet monokrom & aksen semantik
│   │   │   │   └── compose/
│   │   │   │       ├── MainScreen.kt          # Layar utama: header, tab pager, daftar, menu, launcher SAF
│   │   │   │       ├── SheetsAndDialogs.kt    # Sheet Transaksi/Need/Penyesuaian/Ringkasan/Berulang & dialog konfirmasi
│   │   │   │       ├── WalletzComponents.kt   # Komponen UI bersama
│   │   │   │       ├── DonutChart.kt          # Donut chart pengeluaran per kategori (palet 6 warna)
│   │   │   │       ├── HeaderCollapse.kt      # State header yang mengecil saat scroll
│   │   │   │       ├── WalletzBlur.kt         # Blur latar (API 31+) & fallback di bawahnya
│   │   │   │       ├── WalletzHaptics.kt      # Haptic untuk Compose
│   │   │   │       └── WalletzMotion.kt       # Aturan animasi & dukungan Reduce Motion
│   │   │   └── util/
│   │   │       ├── BalanceCalculator.kt       # Saldo, saldo per pocket, selisih penyesuaian & rincian kategori
│   │   │       ├── CsvBackupUtils.kt          # Serializer/parser CSV multi-section & sanitasi formula
│   │   │       ├── CurrencyUtils.kt           # Format Rupiah & parsing nominal anti-overflow
│   │   │       ├── DateSyncUtils.kt           # Batas hari/bulan, timestamp CSV & jadwal anchor-day
│   │   │       └── HapticUtils.kt             # Pemetaan jenis haptic ke konstanta Android
│   │   └── res/                               # Strings (id), font Inter, ikon vektor, aturan backup
│   └── test/java/com/walletz/app/
│       ├── BalanceAndCsvTest.kt               # Ringkasan saldo, transfer, penyesuaian & round-trip CSV
│       ├── CurrencyUtilsTest.kt               # Format Rupiah & parsing nominal
│       ├── DateSyncUtilsTest.kt               # Batas periode, anchor-day tahun kabisat & timestamp ketat
│       ├── HapticUtilsTest.kt                 # Pemetaan haptic & kepatuhan pada pengaturan sistem
│       ├── WalletzMotionTest.kt               # Perilaku animasi pada skala normal/nol/pecahan/tidak valid
│       └── WalletzDatabaseMigrationAndDaoTest.kt  # Migrasi v1->v4, transfer atomik, remap ID & recurring
├── baselineprofile/                           # Template generator baseline profile (belum terhubung ke build)
└── third_party/Inter-LICENSE.txt              # Lisensi font Inter
```

---

## Privasi & Keamanan Data

* **Tanpa Akses Jaringan.** Aplikasi tidak meminta permission network atau internet. Data hanya keluar dari perangkat bila kamu sendiri mengekspor file CSV lewat Storage Access Framework.
* **Layar Terlindungi.** `FLAG_SECURE` dipasang pada jendela utama dan dialog, sehingga screenshot, perekaman layar, dan pratinjau di daftar recent apps tidak menampilkan isi app.
* **Database Dikecualikan dari Cloud Backup.** `backup_rules.xml` dan `data_extraction_rules.xml` mengecualikan `walletz.db`, `walletz.db-shm`, dan `walletz.db-wal` dari backup cloud. Untuk transfer langsung antar perangkat, `walletz.db` tetap disertakan.
* **Mitigasi CSV Formula Injection.** Sel yang diawali `=`, `+`, `-`, `@`, tab, atau carriage return diberi awalan `'` saat ekspor dan dikembalikan otomatis saat impor.
* **Impor yang Hati-Hati.** CSV kosong atau tanpa data Walletz yang valid ditolak tanpa mengubah data lama. Impor yang valid selalu didahului cadangan otomatis dan konfirmasi.

---

## Build dari Source

Prasyarat: **JDK 17** dan Android SDK dengan platform 35 (Android Studio versi terbaru sudah cukup).

```bash
# Unit test (termasuk test migrasi Room & DAO lewat Robolectric)
./gradlew testDebugUnitTest

# Lint
./gradlew lintDebug

# APK debug dan release
./gradlew assembleDebug assembleRelease
```

APK akan muncul di `app/build/outputs/apk/`. Atau unduh APK siap pakai dari halaman [**Releases**](https://github.com/foreversaint2/Walletz/releases).

### Baseline Profile (opsional)

`app/src/main/baseline-prof.txt` sudah berisi profil manual yang mencakup seluruh paket `com.walletz.app`. Folder `baselineprofile/` menyimpan template (`*.template`) untuk membuat profil yang lebih presisi lewat Macrobenchmark. Template ini belum terdaftar di `settings.gradle.kts`, jadi perlu dihubungkan dulu dan dijalankan di perangkat fisik atau emulator API 28+.

---

## Batasan Saat Ini

* Pocket terbatas pada tiga pilihan tetap (**Tunai**, **ShopeePay**, **OVO**) dan mata uang hanya Rupiah.
* Antarmuka hanya tersedia dalam Bahasa Indonesia.
* Backup data hanya lewat CSV. Tidak ada ekspor atau restore file `.db` mentah.

---

## Lisensi

Didistribusikan di bawah **MIT License**. Lihat [`LICENSE`](LICENSE) untuk detailnya.

Font **Inter** disertakan di bawah lisensinya sendiri (OFL-1.1 dan Apache-2.0). Lihat [`third_party/Inter-LICENSE.txt`](third_party/Inter-LICENSE.txt).
