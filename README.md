<div align="center">

<!-- App Icon Hero Slot (uses your bundled Liquid Glass logo — swap path anytime) -->
<img src="app/src/main/res/drawable/ic_launcher_logo.webp" width="116" height="116" alt="Walletz Logo" />

<h1>Walletz</h1>

<p>
  <strong>Offline-First Personal Finance for Android — Engineered with iOS 26 Liquid Glass &amp; 120Hz Physics.</strong>
</p>

<!-- Vibrant Apple System Color Badges -->
<p>
  <img src="https://img.shields.io/badge/Android-13%2B%20(API%2033)-34C759?style=for-the-badge&logo=android&logoColor=white" alt="Android 13+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-007AFF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
  <img src="https://img.shields.io/badge/UI-iOS%2026%20Liquid%20Glass-AF52DE?style=for-the-badge&logo=apple&logoColor=white" alt="iOS 26 Liquid Glass" />
  <img src="https://img.shields.io/badge/Privacy-100%25%20Offline-FF9500?style=for-the-badge&logo=shield&logoColor=white" alt="100% Offline" />
  <img src="https://img.shields.io/badge/Built%20By-saintxvz-111318?style=for-the-badge&logo=github&logoColor=white" alt="saintxvz" />
</p>

<p>
  <a href="https://github.com/saintxvz/Walletz/stargazers"><img src="https://img.shields.io/github/stars/saintxvz/Walletz?style=flat-square&color=FFCC00&labelColor=1C1C1E" alt="Stars" /></a>
  <a href="https://github.com/saintxvz/Walletz/issues"><img src="https://img.shields.io/github/issues/saintxvz/Walletz?style=flat-square&color=FF3B30&labelColor=1C1C1E" alt="Issues" /></a>
  <img src="https://img.shields.io/badge/Cloud%20Calls-0-34C759?style=flat-square&labelColor=1C1C1E" alt="Zero Cloud" />
  <img src="https://img.shields.io/badge/Telemetry-None-007AFF?style=flat-square&labelColor=1C1C1E" alt="Zero Telemetry" />
</p>

<p>
  <em>No accounts. No trackers. No subscriptions. Just raw Kotlin, real-time glass refraction, and absurd attention to detail.</em>
</p>

</div>

---

> [!IMPORTANT]
> **100% Local & Air-Gapped by Design.** Walletz holds **zero** internet permissions, zero analytics SDKs, and zero remote sync. Every Rupiah, pocket, merchant pattern, and notification draft lives strictly on your phone.

## What Makes It Hit Different

Most finance apps feel like clunky webviews begging for your bank login. **Walletz** is built like a native flagship Apple app running natively on Android:

- **Type Like a Human** — Drop `"Kopi kenangan 28k shopeepay"` or `"+Gaji 5.5jt bca"` into **Quick Input** or **Spotlight**. Our offline parser splits amount (`k`/`rb`/`jt`), pocket, type, and auto-fills the category in real time.
- **Zero-Effort QRIS & E-Wallet Auto-Drafts** — Local `NotificationListenerService` silently reads transaction alerts from `ShopeePay`, `OVO`, `GoPay`, `DANA`, `BCA`, `Mandiri`, `BRI`, `BNI`, `Jago`, `SeaBank`, and `Blu`, turning them into 1-tap Home drafts.
- **It Learns Your Habits (Locally)** — `MerchantMemoryStore` remembers your `merchant → (category, pocket)` pairs offline and outranks static keyword guesses.
- **Time-Travel Balance Scrubber** — Drag your finger across the *Spending Flow* chart and watch the Hero Balance odometer roll back to your exact balance on that day—complete with an *Apple Stocks* dotted average line.
- **Anti-Impulse Shield** — Lock wishlist items in **Needs** for `48h` or `7d`. Try checking it early and it literally shakes you off with haptic feedback.

---

## Feature Breakdown

<table>
  <thead>
    <tr>
      <th>Module</th>
      <th>Status</th>
      <th>What's Inside</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td><strong>Liquid Glass Optics</strong></td>
      <td><img src="https://img.shields.io/badge/iOS%2026-AF52DE?style=flat-square" /></td>
      <td>Real-time backdrop blur, chromatic aberration, gyroscope + scroll specular sheen, fingertip touch glow, optical rim-light borders, &amp; cashflow mesh aura.</td>
    </tr>
    <tr>
      <td><strong>Depth &amp; Spring Physics</strong></td>
      <td><img src="https://img.shields.io/badge/120Hz-007AFF?style=flat-square" /></td>
      <td><code>0.94x</code> receding back-card over pure black, auto white status bar, <code>UIScrollView</code> rubber-band overscroll, draggable segmented tabs, &amp; 12-petal daisy spinner.</td>
    </tr>
    <tr>
      <td><strong>Smart Money Tools</strong></td>
      <td><img src="https://img.shields.io/badge/Offline-34C759?style=flat-square" /></td>
      <td>Natural 1-line parser, One-Tap Pocket Rebalance, Auto-Draft QRIS listener, Merchant Memory, Cooling-Off timer, &amp; Passbook pocket stack.</td>
    </tr>
    <tr>
      <td><strong>Exports &amp; Shareables</strong></td>
      <td><img src="https://img.shields.io/badge/Local-FF9500?style=flat-square" /></td>
      <td>1080×1350 iOS 26 Light Mode <strong>Monthly Recap PNG</strong> (Canvas → <code>Pictures/Walletz</code>), formatted <code>.docx</code> reports, and full <code>.csv</code> backup/restore.</td>
    </tr>
    <tr>
      <td><strong>Tactile &amp; Shortcuts</strong></td>
      <td><img src="https://img.shields.io/badge/Craft-FF2D55?style=flat-square" /></td>
      <td>Shake-to-Hide balance, Shake-to-Undo delete, procedural iOS <em>tock</em> soundscape, 4 switchable App Icons, Home Screen Widget, &amp; App Shortcuts.</td>
    </tr>
  </tbody>
</table>

---

## Architecture Blueprint

```text
com.walletz.app
├── data/
│   ├── WalletzDatabase.kt             # Room DB (Transactions, Needs, Pockets)
│   ├── CategoryCatalog.kt             # Bilingual EN/ID taxonomy & keyword heuristics
│   ├── MerchantMemoryStore.kt         # On-device auto-learning merchant memory
│   └── NeedCoolingOffStore.kt         # Anti-impulse lock timers (SharedPreferences + StateFlow)
├── notification/
│   └── WalletzNotificationListener.kt # 100% offline Indonesian e-wallet & QRIS parser
├── ui/
│   ├── hig/                           # Custom iOS 26 HIG system (Squircle, Liquid Glass, Sheets)
│   ├── compose/                       # Screens, Physics, Haptics, Spotlight, Receipt, Craft FX
│   └── theme/                         # Apple System Colors (Light Mode) & SF Pro Typography
├── util/
│   ├── NaturalTxParser.kt             # Free-form natural-language transaction parser
│   ├── MonthlyRecapRenderer.kt        # Local 1080×1350 editorial PNG generator
│   └── BalanceCalculator.kt           # Pure cashflow, overdraft, & rebalance math
└── widget/
    └── WalletzBalanceWidgetProvider.kt # Offline Home Screen balance widget
```

### Core Stack
<p>
  <img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white" />
  <img src="https://img.shields.io/badge/Compose%20BOM-2026.11.01-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" />
  <img src="https://img.shields.io/badge/Room-2.8.4-34C759?style=flat-square" />
  <img src="https://img.shields.io/badge/Backdrop-kyant0%202.0.1-AF52DE?style=flat-square" />
  <img src="https://img.shields.io/badge/SDK-min%2033%20%E2%80%A2%20target%2035%20%E2%80%A2%20compile%2037-FF9500?style=flat-square" />
  <img src="https://img.shields.io/badge/Type-SF%20Pro%20Tabular-111318?style=flat-square" />
</p>

---

## Build It Yourself

```bash
# Clone the repo
git clone https://github.com/saintxvz/Walletz.git
cd Walletz

# Run unit tests + UI token guard (enforces zero hardcoded colors/font sizes)
./gradlew testDebugUnitTest

# Build Release APK
./gradlew assembleRelease
```

> [!TIP]
> **Power-User Setup after Install:**
> 1. Enable **Settings → Auto-Draft Notifications** once to let Walletz catch local QRIS &amp; e-wallet alerts.
> 2. Switch your launcher aesthetic anytime via **Settings → App Icon** (*Light*, *Obsidian*, *Titanium*, *Blue*).
> 3. Toggle **Settings → Subtle UI Clicks** if you want the procedural iOS *tock* soundscape on wheel pickers and tab scrubbing.

---

<div align="center">

Crafted with zero shortcuts by [**@saintxvz**](https://github.com/saintxvz)  
<sub>Star the repo if you appreciate native-grade Android craft.</sub>

</div>
