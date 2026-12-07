&lt;div align=&quot;center&quot;&gt;

&lt;!-- App Icon Hero Slot (uses your bundled Liquid Glass logo — swap path anytime) --&gt;
&lt;img src=&quot;app/src/main/res/drawable/ic_launcher_logo.webp&quot; width=&quot;116&quot; height=&quot;116&quot; alt=&quot;Walletz Logo&quot; /&gt;

&lt;h1&gt;Walletz&lt;/h1&gt;

&lt;p&gt;
  &lt;strong&gt;Offline-First Personal Finance for Android — Engineered with iOS 26 Liquid Glass &amp;amp; 120Hz Physics.&lt;/strong&gt;
&lt;/p&gt;

&lt;!-- Vibrant Apple System Color Badges --&gt;
&lt;p&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Android-13%2B%20(API%2033)-34C759?style=for-the-badge&amp;logo=android&amp;logoColor=white&quot; alt=&quot;Android 13+&quot; /&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Kotlin-Jetpack%20Compose-007AFF?style=for-the-badge&amp;logo=kotlin&amp;logoColor=white&quot; alt=&quot;Kotlin + Compose&quot; /&gt;
  &lt;img src=&quot;https://img.shields.io/badge/UI-iOS%2026%20Liquid%20Glass-AF52DE?style=for-the-badge&amp;logo=apple&amp;logoColor=white&quot; alt=&quot;iOS 26 Liquid Glass&quot; /&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Privacy-100%25%20Offline-FF9500?style=for-the-badge&amp;logo=shield&amp;logoColor=white&quot; alt=&quot;100% Offline&quot; /&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Built%20By-saintxvz-111318?style=for-the-badge&amp;logo=github&amp;logoColor=white&quot; alt=&quot;saintxvz&quot; /&gt;
&lt;/p&gt;

&lt;p&gt;
  &lt;a href=&quot;https://www.google.com/search?q=https://github.com/saintxvz/Walletz/stargazers&quot;&gt;&lt;img src=&quot;https://img.shields.io/github/stars/saintxvz/Walletz?style=flat-square&amp;color=FFCC00&amp;labelColor=1C1C1E&quot; alt=&quot;Stars&quot; /&gt;&lt;/a&gt;
  &lt;a href=&quot;https://www.google.com/search?q=https://github.com/saintxvz/Walletz/issues&quot;&gt;&lt;img src=&quot;https://img.shields.io/github/issues/saintxvz/Walletz?style=flat-square&amp;color=FF3B30&amp;labelColor=1C1C1E&quot; alt=&quot;Issues&quot; /&gt;&lt;/a&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Cloud%20Calls-0-34C759?style=flat-square&amp;labelColor=1C1C1E&quot; alt=&quot;Zero Cloud&quot; /&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Telemetry-None-007AFF?style=flat-square&amp;labelColor=1C1C1E&quot; alt=&quot;Zero Telemetry&quot; /&gt;
&lt;/p&gt;

&lt;p&gt;
  &lt;em&gt;No accounts. No trackers. No subscriptions. Just raw Kotlin, real-time glass refraction, and absurd attention to detail.&lt;/em&gt;
&lt;/p&gt;

&lt;/div&gt;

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

&lt;table&gt;
  &lt;thead&gt;
    &lt;tr&gt;
      &lt;th&gt;Module&lt;/th&gt;
      &lt;th&gt;Status&lt;/th&gt;
      &lt;th&gt;What&#39;s Inside&lt;/th&gt;
    &lt;/tr&gt;
  &lt;/thead&gt;
  &lt;tbody&gt;
    &lt;tr&gt;
      &lt;td&gt;&lt;strong&gt;Liquid Glass Optics&lt;/strong&gt;&lt;/td&gt;
      &lt;td&gt;&lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/iOS%252026-AF52DE%3Fstyle%3Dflat-square&quot; /&gt;&lt;/td&gt;
      &lt;td&gt;Real-time backdrop blur, chromatic aberration, gyroscope + scroll specular sheen, fingertip touch glow, optical rim-light borders, &amp;amp; cashflow mesh aura.&lt;/td&gt;
    &lt;/tr&gt;
    &lt;tr&gt;
      &lt;td&gt;&lt;strong&gt;Depth &amp;amp; Spring Physics&lt;/strong&gt;&lt;/td&gt;
      &lt;td&gt;&lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/120Hz-007AFF%3Fstyle%3Dflat-square&quot; /&gt;&lt;/td&gt;
      &lt;td&gt;&lt;code&gt;0.94x&lt;/code&gt; receding back-card over pure black, auto white status bar, &lt;code&gt;UIScrollView&lt;/code&gt; rubber-band overscroll, draggable segmented tabs, &amp;amp; 12-petal daisy spinner.&lt;/td&gt;
    &lt;/tr&gt;
    &lt;tr&gt;
      &lt;td&gt;&lt;strong&gt;Smart Money Tools&lt;/strong&gt;&lt;/td&gt;
      &lt;td&gt;&lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/Offline-34C759%3Fstyle%3Dflat-square&quot; /&gt;&lt;/td&gt;
      &lt;td&gt;Natural 1-line parser, One-Tap Pocket Rebalance, Auto-Draft QRIS listener, Merchant Memory, Cooling-Off timer, &amp;amp; Passbook pocket stack.&lt;/td&gt;
    &lt;/tr&gt;
    &lt;tr&gt;
      &lt;td&gt;&lt;strong&gt;Exports &amp;amp; Shareables&lt;/strong&gt;&lt;/td&gt;
      &lt;td&gt;&lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/Local-FF9500%3Fstyle%3Dflat-square&quot; /&gt;&lt;/td&gt;
      &lt;td&gt;1080×1350 iOS 26 Light Mode &lt;strong&gt;Monthly Recap PNG&lt;/strong&gt; (Canvas → &lt;code&gt;Pictures/Walletz&lt;/code&gt;), formatted &lt;code&gt;.docx&lt;/code&gt; reports, and full &lt;code&gt;.csv&lt;/code&gt; backup/restore.&lt;/td&gt;
    &lt;/tr&gt;
    &lt;tr&gt;
      &lt;td&gt;&lt;strong&gt;Tactile &amp;amp; Shortcuts&lt;/strong&gt;&lt;/td&gt;
      &lt;td&gt;&lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/Craft-FF2D55%3Fstyle%3Dflat-square&quot; /&gt;&lt;/td&gt;
      &lt;td&gt;Shake-to-Hide balance, Shake-to-Undo delete, procedural iOS &lt;em&gt;tock&lt;/em&gt; soundscape, 4 switchable App Icons, Home Screen Widget, &amp;amp; App Shortcuts.&lt;/td&gt;
    &lt;/tr&gt;
  &lt;/tbody&gt;
&lt;/table&gt;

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
&lt;p&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&amp;logo=kotlin&amp;logoColor=white&quot; /&gt;
  &lt;img src=&quot;https://img.shields.io/badge/Compose%20BOM-2026.11.01-4285F4?style=flat-square&amp;logo=jetpackcompose&amp;logoColor=white&quot; /&gt;
  &lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/Room-2.8.4-34C759%3Fstyle%3Dflat-square&quot; /&gt;
  &lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/Backdrop-kyant0%25202.0.1-AF52DE%3Fstyle%3Dflat-square&quot; /&gt;
  &lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/SDK-min%252033%2520%25E2%2580%25A2%2520target%252035%2520%25E2%2580%25A2%2520compile%252037-FF9500%3Fstyle%3Dflat-square&quot; /&gt;
  &lt;img src=&quot;https://www.google.com/search?q=https://img.shields.io/badge/Type-SF%2520Pro%2520Tabular-111318%3Fstyle%3Dflat-square&quot; /&gt;
&lt;/p&gt;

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

&lt;div align=&quot;center&quot;&gt;

Crafted with zero shortcuts by [@saintxvz](https://www.google.com/search?q=https://github.com/saintxvz)  
&lt;sub&gt;Star the repo if you appreciate native-grade Android craft.&lt;/sub&gt;

&lt;/div&gt;
