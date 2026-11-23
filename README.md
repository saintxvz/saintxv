<div align="center">

<h1>WALLETZ</h1>

<p><strong>Offline multi-pocket personal finance tracker for Android.</strong></p>

<p>Built with Kotlin, Jetpack Compose, and Room (SQLite) for daily expense logging without accounts, cloud sync, or bank APIs.</p>

<p>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-000000?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-000000?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-000000?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Room-SQLite%20v4-000000?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room SQLite v4" />
  <img src="https://img.shields.io/badge/Network-Offline-000000?style=for-the-badge&logo=airplane&logoColor=white" alt="Offline" />
  <img src="https://img.shields.io/badge/License-MIT-000000?style=for-the-badge&logo=opensourceinitiative&logoColor=white" alt="MIT License" />
</p>

<p>
  <a href="https://github.com/foreversaint2/Walletz/releases">
    <img src="https://img.shields.io/badge/Download_APK-v1.1.0_Release-FFFFFF?style=for-the-badge&logo=github&logoColor=000000" alt="Download APK" />
  </a>
</p>

---

### Features

| Area | Details |
| :--- | :--- |
| **Multi-Pocket Ledger** | Manual tracking for **Tunai**, **ShopeePay**, and **OVO** with cumulative, current-month, or specific-date filters. |
| **Monochrome OLED UI** | Pitch-black `#000000` background, tabular odometer digits, tap-to-mask balances, and two-stage scroll-collapsing header. |
| **Transfers & Recurring** | Pocket-to-pocket transfers, manual balance adjustments, and `Daily` / `Weekly` / `Monthly` recurring schedules. |
| **Needs & Swipe Actions** | Planned expense checklist that auto-logs when checked off, plus swipe-to-delete with confirmation and undo. |
| **Category Summary** | Donut chart and per-category breakdown excluding internal transfers and balance adjustments. |
| **CSV Export & Import** | Multi-section UTF-8 CSV backup with formula sanitization and automatic local pre-import snapshots. |

---

### Privacy & Local Storage

No `INTERNET` permission is declared in `AndroidManifest.xml` — records stay in local SQLite storage unless exported manually.<br/>
Uses `FLAG_SECURE` to block screenshots/recents previews and excludes database files from cloud backups.

---

### Build

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

---

<sub>MIT License · Built with Kotlin, Jetpack Compose & Room</sub>

</div>
