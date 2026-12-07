<div align="center">

<h1>Walletz</h1>

<p>
  <strong>100% Offline-First Personal Finance for Android — Crafted with iOS 26 HIG &amp; Liquid Glass Precision.</strong>
</p>

<p>
  <img src="https://img.shields.io/badge/Platform-Android%2013%2B%20(API%2033)-34C759?style=for-the-badge&logo=android&logoColor=white" alt="Android 13+" />
  <img src="https://img.shields.io/badge/Kotlin-2.x%20%2B%20Jetpack%20Compose-007AFF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin & Compose" />
  <img src="https://img.shields.io/badge/Design-iOS%2026%20Liquid%20Glass-111318?style=for-the-badge&logo=apple&logoColor=white" alt="iOS 26 Liquid Glass" />
  <img src="https://img.shields.io/badge/Network-0%25%20Cloud%20%E2%80%A2%20100%25%20Local-FF9500?style=for-the-badge" alt="100% Offline" />
</p>

<p>
  <em>No accounts. No trackers. No subscriptions. Just liquid physics, tactile haptics, and total clarity over your money.</em>
</p>

</div>

---

## Why Walletz?

Most personal finance apps feel like spreadsheets wrapped in sluggish webviews—or demand your bank credentials on a remote server. **Walletz** takes the opposite route:

- **Zero-Cloud Privacy**: Every transaction, pocket, merchant memory, and notification draft stays strictly on-device (`Room` + `SharedPreferences`). Zero analytics SDKs, zero network permissions.
- **Native iOS 26 Craft on Android**: Real-time backdrop refraction (`Liquid Glass`), continuous Apple squircle geometry (`G2` superellipses), `0.94x` receding sheet depth with dynamic status-bar inversion, `UIScrollView` rubber-band physics, and calibrated `SF Pro` tabular typography.
- **Built for Speed**: Log an expense in one line (`"Kopi kenangan 28k shopeepay"`), auto-capture local QRIS/e-wallet notifications with 1 tap, or scrub your historical balance directly on the spending chart.

---

## Highlight Features

### Smart Offline Finance Engine
| Feature | What It Does |
| :--- | :--- |
| **Natural One-Line Input** | Type `"Kopi 28k shopeepay"` or `"+Gaji 5.5jt bca"` — parses amount (`k`/`rb`/`jt`), pocket, type, and category offline in real time. |
| **Auto-Draft Notifications** | Built-in offline `NotificationListenerService` captures Indonesian e-wallet & bank notifications (`ShopeePay`, `OVO`, `GoPay`, `DANA`, `BCA`, `Mandiri`, `BRI`, `BNI`, `Jago`, `SeaBank`, `Blu`) into 1-tap Home drafts. |
| **Auto-Learning Merchant Memory** | Silently learns `merchant + type → (category, pocket)` locally on every save and outranks static keyword rules. |
| **One-Tap Pocket Rebalance** | When a pocket runs short during an expense, Walletz finds a donor pocket that covers the shortfall and offers an atomic 1-tap top-up & continue. |
| **Anti-Impulse Cooling-Off Timer** | Lock wishlist items in **Needs** for `48h` or `7d` — blocks impulse checkoffs with shake + countdown badge until the timer expires. |
| **Monthly Editorial Recap PNG** | Renders a 1080×1350 iOS 26 Light Mode recap card (Net Cashflow, Savings Rate %, Top Category, Zero-Spend Days) locally via Android `Canvas` directly to `Pictures/Walletz`. |
| **DOCX & CSV Backup** | Export formatted monthly `.docx` reports or full `.csv` backups/restores completely offline. |

### iOS 26 HIG & Liquid Glass Craft
- **Liquid Glass Optics**: Real-time backdrop blur with subtle chromatic aberration, gyroscope + scroll-velocity specular light shift, fingertip touch specular glow, and optical rim-light borders.
- **Authentic Sheet Depth Physics**: Full-height sheets recede the root screen to `0.94x` over pure black with synchronized spring curves, an 11% dimming veil, and automatic light/dark status-bar icon inversion.
- **Time-Travel Balance Scrubber**: Drag across the 7-day *Spending Flow* chart and watch the Hero Balance odometer morph live to your historical balance on that exact day—complete with an Apple Stocks dotted average baseline.
- **Spotlight & Apple Wallet Receipt**: Tap the Spotlight icon in the header to quick-log or search from anywhere; tap any transaction row to expand an Apple Wallet-style receipt card from the row's exact screen coordinates.
- **Passbook Pocket Stack & Alternate App Icons**: Interactive stacked pocket cards in *Manage Pockets*, plus 4 switchable launcher icon themes (*Light*, *Obsidian*, *Titanium*, *Blue*) right inside Settings.
- **Tactile Feedback & Gestures**: Shake-to-Hide balance (*Ghost Gesture*), Shake-to-Undo recent deletion, draggable `UISegmentedControl`, 12-petal `UIRefreshControl` daisy spinner, optional procedural iOS *tock* soundscape, and Home Screen Balance Widget + App Shortcuts.

---

## Tech Stack & Architecture

```text
com.walletz.app
├── data/
│   ├── WalletzDatabase.kt          # Room DB (Transactions, Needs, Pockets)
│   ├── CategoryCatalog.kt          # Bilingual EN/ID catalog & keyword heuristics
│   ├── MerchantMemoryStore.kt      # Offline auto-learning merchant → category/pocket
│   └── NeedCoolingOffStore.kt      # Offline anti-impulse timer state (StateFlow)
├── notification/
│   └── WalletzNotificationListener.kt  # Local QRIS/e-wallet notification parser
├── ui/
│   ├── hig/                        # iOS 26 HIG Design System (Squircle, Liquid Glass, Sheets)
│   ├── compose/                    # Screens, Physics, Haptics, Spotlight, Receipt, Craft FX
│   └── theme/                      # Apple System Colors (Light Mode) & SF Pro Typography
├── util/
│   ├── NaturalTxParser.kt          # Offline natural-language transaction parser
│   ├── MonthlyRecapRenderer.kt     # 1080×1350 Canvas PNG editorial recap renderer
│   ├── BalanceCalculator.kt        # Pure cashflow & pocket math
│   └── CsvBackupUtils.kt / DocxReportGenerator.kt
└── widget/
    └── WalletzBalanceWidgetProvider.kt # 100% offline Home Screen widget
```

- **Language & UI**: Kotlin, Jetpack Compose (BOM `2026.11.01`), Material 3 (foundation only; custom iOS 26 HIG surface layer)
- **Liquid Glass Engine**: `io.github.kyant0:backdrop:2.0.1`
- **Persistence**: Room `2.8.4` + `SharedPreferences` + Kotlin `StateFlow`
- **Typography**: Bundled `SF Pro Display` & `SF Pro Text` with tabular numerals (`tnum`)
- **Min / Target / Compile SDK**: `minSdk 33` (Android 13) · `targetSdk 35` · `compileSdk 37`

---

## Build & Run

```bash
# 1. Clone repository
git clone https://github.com/saintxvz/Walletz.git
cd Walletz

# 2. Run unit tests & UI token guard
./gradlew testDebugUnitTest

# 3. Build Release APK
./gradlew assembleRelease
```

> **Tip**: To enable **Auto-Draft Notifications (QRIS / E-Wallet)** after installing the APK, open **Settings → Auto-Draft Notifications** inside Walletz and grant Notification Access once. Everything is processed strictly on-device.

---

<div align="center">

Built with obsessive attention to detail by [**@saintxvz**](https://github.com/saintxvz)

</div>
