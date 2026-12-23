<div align="center">

<img src="res/drawable-nodpi/app_icon.png" alt="Controlatron" width="150" />

# Controlatron

**Your Android phone becomes a low-latency Bluetooth HID gamepad — drawn in Rust, owned by you.**

[![Latest release](https://img.shields.io/badge/release-v9.12--rust-6C5CE7?style=for-the-badge&logo=github)](https://github.com/mdc385/Controlatron/releases/tag/v9.12-rust)
[![Platform](https://img.shields.io/badge/Android-10%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-download)
[![Engine](https://img.shields.io/badge/engine-Rust%20%C2%B7%20tiny--skia%20%C2%B7%20rustybuzz-FF7043?style=for-the-badge&logo=rust&logoColor=white)](docs/ARCHITECTURE.md)
[![Languages](https://img.shields.io/badge/languages-9-00B894?style=for-the-badge&logo=googletranslate&logoColor=white)](#-languages)
[![License](https://img.shields.io/badge/license-Source--Available%20%C2%B7%20No%20Resale-E17055?style=for-the-badge)](LICENSE)
[![Owner](https://img.shields.io/badge/owner-Mouhamed%20Dhia%20Chemkhi%20%C2%B7%20Xoventic-2D3436?style=for-the-badge)](https://github.com/mdc385)

**English** · [العربية](README.ar.md)

</div>

---

## 📸 Preview

<div align="center">
<table>
<tr>
<td align="center"><img src="docs/images/screenshots/pad.png" alt="Pad screen" width="420" /><br/><b>🎮 Pad</b><br/><sub>Console-style gamepad, pixel-matched to Java v8.1</sub></td>
<td align="center"><img src="docs/images/screenshots/menu.png" alt="Side menu" width="420" /><br/><b>📂 Menu</b><br/><sub>Link status, presets and shortcuts</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/screenshots/themes.png" alt="Themes" width="420" /><br/><b>🎨 Themes</b><br/><sub>5 gradient themes</sub></td>
<td align="center"><img src="docs/images/screenshots/feel.png" alt="Feel settings" width="420" /><br/><b>🎛️ Feel</b><br/><sub>Deadzone, curves, swaps and report rate</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/screenshots/languages.png" alt="Language grid" width="420" /><br/><b>🌍 Languages</b><br/><sub>9 languages including full Arabic RTL</sub></td>
<td align="center"><img src="docs/images/screenshots/system.png" alt="System tab" width="420" /><br/><b>⚙️ System</b><br/><sub>Startup, profiles, about and ownership</sub></td>
</tr>
</table>
</div>

> Screenshots come from the Android emulator (API 35, 2400×1080).

---

## ✨ What is Controlatron?

Controlatron turns an Android phone into a wireless **Bluetooth HID gamepad**
that any PC, console-style game or emulator sees as a normal controller.
The whole interface — pad, menus, settings, text — is drawn in Rust with
`tiny-skia` and shaped with `rustybuzz`, so there is no Java UI framework,
no WebView and no ads. The pad is a line-for-line port of the original Java
v8.1 design, verified against it pixel by pixel.

<table>
<tr>
<td width="33%" valign="top">

### 🎮 True HID gamepad
Standard Bluetooth HID device role with report ID 1, rumble output report
and feature report 3. 7-byte frozen layout gives the PC a real gamepad —
no PC driver or app needed.

</td>
<td width="33%" valign="top">

### ⚡ Low latency
125 / 250 / 500 Hz report rate, 8 ms frame pacing, cached static pad layer
and dirty-rect redraws. Stick movement is sent on change, buttons go out
immediately.

</td>
<td width="33%" valign="top">

### 🎨 Made to look good
5 gradient themes, Nintendo / Xbox /
PlayStation button styles, matching sticks and optional 3D button caps.

</td>
</tr>
<tr>
<td valign="top">

### 🕹️ Tuned for every game
8 presets — Default, FPS, Racing, Casual, Fighting, Retro, MOBA,
Platformer — change stick feel, deadzone, curve, swaps and report rate in
one tap.

</td>
<td valign="top">

### 🌍 9 languages
العربية · English · 中文 · Español · Français · Deutsch · Português ·
Русский · Türkçe. Arabic is fully right-to-left, with a calligraphic
splash screen.

</td>
<td valign="top">

### 🔄 Automatic updates
When a new version is published on GitHub Releases, an **Update** row
appears in Settings → System — no pop-up interrupts play. One tap
downloads the APK that matches the installed build (universal, arm64 or
armv7), opens the Android installer and reopens the app after the update.

</td>
</tr>
</table>

---

## 📥 Download

### New in v9.12
- **Faster in-app update**: the automatic background update option is removed. The in-app download uses a 128 KB buffer, buffered reading and a high-priority thread, so it is faster on a good connection.
- **Update alert and loading ring**: a yellow `!` badge shows on the starting side of the Update row when a new release is ready, and an animated loading ring in the theme colour spins there while the app checks or downloads. The side menu Settings button also shows the yellow `!` badge.
- **Icons**: settings tabs (Pad, Look, Feel, System), menu buttons (Settings, Pair, Help), the Update row and the Test vibration button now have small vector icons in the theme colour.
- **Idle snooze**: after the time you choose (5 minutes by default, 1 to 30 minutes in Settings > System) with no touch and no held control, the app enters snooze: it sends a neutral report once, stops input reports, dims the screen and shows "Snooze - tap to wake". Tap to wake.
- **Update security**: the check and download only allow HTTPS URLs on GitHub hosts (including GitHub's content CDN, also after redirects). The APK must have the Controlatron package name and a valid signer before install; a wrong file is rejected and deleted. Cleartext traffic is off in the manifest.
- **Bluetooth security and strength**: connections are accepted only from paired (bonded) devices, the address and bond state are checked, report requests are size-limited and queues are cleared on disconnect. Reconnect and register retries are faster (250 ms reconnect, 2.5 s watchdogs).
- **Vibration fix**: vibration uses the touch channel (works in silent mode and Do Not Disturb), handles motors without amplitude control, has a minimum length and falls back to a view haptic tick if the vibrator call fails. PC rumble uses the same path.
- **Version 9.12-Rust, versionCode 18.**

### New in v9.11
- **Mouse fix**: the PC no longer moves the cursor by itself in controller mode. The HID device now has one descriptor with a gamepad collection and a mouse collection; switching modes reconnects the link without changing the descriptor. Mouse reports are coalesced and sent at up to 200 per second, with no old moves in a queue, and the cursor moves faster.
- **Mouse mode connects as a mouse**: entering Mouse mode disconnects the controller link and reconnects it as a mouse; returning disconnects and reconnects as a controller.
- **Cleaner side menu**: the quick settings rows are removed. Use the single Settings button for controller settings and app settings.
- **Theme swatches are visible**: each theme row shows a bright accent ring, a theme gradient and a centre dot.
- **Real 3D press**: 3D pad buttons and 3D UI buttons tilt toward the finger instead of always moving straight down.
- **Aligned layout editor**: a 5 % grid is drawn, and dragged buttons snap to the grid, so controls line up cleanly.

### New in v9.10
- **Old orange icon is back**: the launcher icon is again the old white gamepad on the orange gradient plate (#FF9600 to #FF2E00). All launcher sizes, round icons and the adaptive icon are rebuilt from it.
- **App name is now just "Controlatron"** in the launcher and app info.

### New in v9.9
- **Mouse mode fixed**: cursor moves with no extra delay (reports sent at once in order), smoother slow drags (no +-1 px jitter), and speed that matches the physical screen size.
- **Scroll is usable again**: one wheel step per ~7 % of the screen side (was far too fast and jumped many steps per move). Scroll speed slider and Invert scroll still apply.
- **No more phone-side lag while scrolling**: scrolling no longer redraws the whole screen on every finger move.

### New in v9.8
- **Better button press animation**: the button sinks with a fast, smooth curve and pops back with a small bounce. A soft glow ring and a thin highlight show the press clearly.
- **Fixed the press animation background**: pressing a button no longer copies or smears the pixels behind it, so cards, gradients and dividers stay clean. The animation also uses no memory per frame now.

### New in v9.7
- **Paired PCs list** in the menu: tap a paired computer to connect at once.
- **Send log** button on the crash card: shares the crash log with Android's share sheet.
- **Gamepad identity**: changing the button style re-registers the pad so the PC shows the new name (Xbox, PlayStation, Switch style).
- **Turbo buttons** for A/B/X/Y with adjustable speed.
- **Mouse upgrades**: middle click button, scroll speed slider and invert scroll.
- **Five profile slots**: rename a slot by tapping its name, delete it with Del.
- **Auto update in background** toggle in Update, plus the release notes shown in the Update card.
- Config: new keys `mouse_scroll_pct`, `mouse_invert_scroll`, `turbo_mask`, `turbo_hz`, `auto_update`.

Get the latest APKs from the [**v9.12-rust release**](https://github.com/mdc385/Controlatron/releases/tag/v9.12-rust).
Every release ships **three APKs**:

| APK | Native libraries | Use it on |
| --- | --- | --- |
| [**Controlatron-Rust-v9.12.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.12-rust/Controlatron-Rust-v9.12.apk) | `arm64-v8a` + `armeabi-v7a` + `x86_64` | Any phone or emulator — **recommended** |
| [**Controlatron-Rust-v9.12-arm64.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.12-rust/Controlatron-Rust-v9.12-arm64.apk) | `arm64-v8a` | Modern 64-bit phones (smaller download) |
| [**Controlatron-Rust-v9.12-armv7.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.12-rust/Controlatron-Rust-v9.12-armv7.apk) | `armeabi-v7a` | Older 32-bit phones |

Each APK is signed (v1 + v2 + v3) with the Controlatron release key and
aligned with `zipalign -P 16`.

**Requirements:** Android 9 (API 28) or newer, Bluetooth, and a PC or
console-style device that accepts Bluetooth HID controllers.

### Install

1. Download the APK for your phone (or the universal one if unsure).
2. Open it on the phone and allow installing from this source.
3. Launch **Controlatron**, allow the Nearby devices / Bluetooth permission.
4. Press **PAIR A PC**, then pair "Controlatron" from the PC's Bluetooth
   settings. It reconnects automatically next time.

> **Coming from v9.2 or older:** v9.12 uses a new signing key. Remove the old
> app once, then install the new APK. Later updates work normally; if the key
> ever changes again, the updater saves the new APK to Downloads and offers
> to remove the old version.

---

## 🧩 Features

### 🎮 Pad
- 18 controls: A/B/X/Y, D-pad, L/R, ZL/ZR, L3/R3, PLUS, MINUS, HOME,
  CAPTURE and MENU, with two analog sticks.
- Multi-touch with one finger per control — a second finger cannot steal a
  stick or button.
- Mobile sticks (base follows the finger inside a clamp circle) or fixed
  sticks; adjustable travel, knob travel and deadzone snap.
- Focus mode hides non-essential controls for a clean screen.
- MENU button can sit on the left for right-handed or left-handed use.
- Pad, stick, button and menu button sizes are adjustable.
- **Edit layout**: drag any button on the pad to move it, select it and use
  - / + to resize it on its own. Reset layout in one tap.

### 🖱️ Mouse mode
- Use the phone as a standard Bluetooth HID mouse: same link, no app or
  driver on the PC. Switch it from the side menu (**Mouse mode**) or
  Settings → Feel.
- One-finger drag moves the cursor, tap is left click, two-finger drag
  scrolls, two-finger tap is right click. The big **LEFT CLICK** and
  **RIGHT CLICK** buttons hold the buttons down.
- Mouse speed slider 40–200 %.
- Switching mode re-registers the Bluetooth HID link by itself; pair or
  reconnect from the PC once.

### 🎨 Look
- 5 gradient themes.
- Nintendo, Xbox and PlayStation button faces and labels, with automatic or
  overridden stick style.
- 3D buttons with a pressed-down animation in the menu and settings;
  optional 3D pad buttons (experimental).
- Adjustable button size, pad scale and UI scale.

### 🎛️ Feel
- Deadzone 0–30 % and 4 response curves: Linear, Precision, Responsive,
  Turbo.
- Invert X / Invert Y, swap A/B and X/Y, swap L/R and ZL/ZR, swap sticks.
- Report rate: 125 Hz, 250 Hz or 500 Hz.
- Touch haptics with strength and length, PC rumble to phone vibration, and
  a **Test vibration** button.
- 8 game presets: Default, FPS, Racing, Casual, Fighting, Retro, MOBA,
  Platformer.

### 🩹 Stability
- Crash handler: an error writes a log file, and the next start shows a
  short card that says the app recovered and where the log is. Java errors
  are logged the same way.
- Bluetooth link keeps trying to reconnect after many failures (slow retry
  every 5 s), and recovers by itself when Bluetooth is turned off and on.
- Report sender reuses its buffers, so no memory is allocated per report.
- Frame pacing is 60 fps for menus (was about 120 fps), so old phones run
  cooler and the battery lasts longer.

### 🔄 Updates
- Quiet check on each app start against the latest GitHub release; a
  failed check never interrupts.
- Works on Android 9 (API 28): old phones get the universal or armv7 APK,
  and a signing-key change saves the APK to Downloads with the legacy
  storage path on Android 9.
- Settings → System shows **Update available** with the new version and
  the APK type (`universal`, `arm64` or `armv7`).
- The app detects which APK is installed now (universal, arm64-only or
  armv7-only) and downloads the same type for the new version.
- Download progress is shown in the row. When the file is ready, Android
  asks you to confirm the install. After the install the app reopens by
  itself.
- **Check for updates** re-checks at any time; **Up to date** means you
  have the newest release.
- Before the first update the row may ask for **Install unknown apps** and
  **Display over other apps**. Android needs both: the first to start the
  install, the second to let Controlatron reopen itself after the update.
  The app does not draw anything over other apps.
- If a release is signed with a new key, the update row changes to **Update
  needs a fresh install**. The APK is saved to Downloads and tapping the row
  opens Android's uninstall dialog for the old app; then install the APK
  from Downloads.

<div align="center">
<img src="docs/images/screenshots/update.png" alt="Update row in Settings" width="640" />
</div>

### ⚙️ System
- 9 languages with instant switching and full RTL for Arabic.
- Keep screen on, menu side, show splash screen, replay tutorial.
- Device profiles: a slot saved while a PC is connected remembers that PC
  and loads by itself when that PC connects again.
- Live statistics: reports sent, send failures, link state.
- About: developer **Mouhamed Dhia Chemkhi**, publisher **Xoventic**,
  version, engine and design source.

### 🔗 Bluetooth HID link
- Registers as a Bluetooth HID device, becomes discoverable for pairing
  and reconnects to the bonded PC.
- Sends the frozen 7-byte report (same axis math, deadzone and curve as
  the legacy native core) at the chosen rate, with a 1 s heartbeat.
- Push buttons bypass the rate limit.
- PC rumble output report drives the phone vibration motor.
- Clear link states in the menu: starting, ready, connected, disconnected,
  Bluetooth off, permission needed, retrying.
- **Allow Bluetooth permission** button in the side menu when Android
  blocks the Nearby devices prompt; after two denials it opens the app
  settings page.
- **PC has no Bluetooth?** button in the side menu opens a help card: use a
  cheap USB Bluetooth dongle (Windows has the driver built in, no software
  needed), then pair Controlatron from Windows Bluetooth settings.
- No app or driver on the PC: Windows, Android TV, phones and consoles see
  Controlatron as a standard Bluetooth HID gamepad.

### 🌍 Languages
| | | | |
| --- | --- | --- | --- |
| 🇸🇦 العربية (RTL) | 🇬🇧 English | 🇨🇳 中文 | 🇪🇸 Español |
| 🇫🇷 Français | 🇩🇪 Deutsch | 🇵🇹 Português | 🇷🇺 Русский |
| 🇹🇷 Türkçe | | | |

Arabic text is shaped and laid out right-to-left in Rust; Chinese uses
bundled Noto Sans SC subsets, and Cyrillic uses a system font fallback.

---

## 🏗️ Architecture

```text
┌──────────────────────────────────────────────────────────────────────┐
│                      Controlatron app (Rust)                         │
│  app/controlatron/src                                               │
│                                                                      │
│  lib.rs       NativeActivity loop, input routing, redraw             │
│  config.rs    settings, 5 themes, presets, cfg file                 │
│  geom.rs      pad geometry (Java v8.1 formulas)                      │
│  art.rs       embedded PNG artwork                                   │
│  text.rs      rustybuzz + fontdue: Arabic, CJK, Cyrillic, labels     │
│  input.rs     hit tests, sticks, finger ownership                    │
│  pad.rs       cached static pad layer + dynamic overlay              │
│  ui.rs        side menu, 4 settings tabs, widgets                     │
│  hid.rs       7-byte HID report encoder (deadzone, curve)            │
│  platform.rs  fullscreen / immersive JNI calls                       │
│  i18n.rs      9-language string table                                │
└───────────────┬──────────────────────────────────────────────────────┘
                │ JNI
┌───────────────▼──────────────────────────────────────────────────────┐
│  HidBridge.java  (compiled to classes.dex)                           │
│  BluetoothHidDevice registration · sender thread · rumble · pairing  │
└───────────────┬──────────────────────────────────────────────────────┘
                │ Bluetooth HID (report ID 1, 7 bytes)
             PC / game
```

### Repository layout

```text
Controlatron/
├── app/                       Android app (Rust)
│   ├── AndroidManifest.xml
│   ├── build.ps1              builds universal + arm64 + armv7 APKs
│   ├── android/…/HidBridge.java   Bluetooth HID JNI bridge
│   └── controlatron/          Rust crate (src/, Cargo.toml)
├── res/                       shared Android resources (icons, fonts, sounds)
├── assets/                    shared assets (Roboto, Aref Ruqaa, icon art)
├── tools/                     icon, artwork and font-subset generators
├── docs/                      architecture, development log, design, images
│   ├── ARCHITECTURE.md
│   ├── DEVELOPMENT.md
│   ├── design/                design system notes
│   ├── images/                previews and app screenshots
│   └── release-notes/         older version notes (v4.1 – v8.1)
├── CHANGELOG.md
├── SECURITY.md
├── THIRD_PARTY_NOTICES.md
├── LICENSE                    Controlatron Source-Available License
└── README.md / README.ar.md
```

More detail: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## 🛠️ Build from source

**Requirements**

- Android SDK with platform 35/36 and NDK (found via `ANDROID_SDK_ROOT` or
  standard install folders)
- JDK 17 (`JAVA_HOME`)
- Rust with targets `aarch64-linux-android`, `armv7-linux-androideabi`,
  `x86_64-linux-android`
- `switchpad.keystore` in the repository root and the password in an
  environment variable — never in a file:

```powershell
$env:SWITCHPAD_KS_PASS = '<keystore password>'
powershell -NoProfile -ExecutionPolicy Bypass -File app\build.ps1
```

The script compiles the Rust crate for three ABIs, compiles
`HidBridge.java` with `javac` + `d8`, links resources with `aapt2`, then
packs, aligns (`zipalign -P 16`), signs and verifies three APKs in
`release/`:

- `Controlatron-Rust-v9.12.apk` (universal)
- `Controlatron-Rust-v9.12-arm64.apk`
- `Controlatron-Rust-v9.12-armv7.apk`

No Gradle is used.

---

## 🔐 Privacy and security

- **Network only for updates.** The app contacts `api.github.com` to read
  the latest release and downloads the official APK from `github.com`.
  It has no other network code.
- **No accounts, ads, analytics or trackers.**
- **Local settings.** Settings are saved in the app's private data folder
  (`controlatron-rust.cfg`).
- **Android installer and reopen permissions.** `REQUEST_INSTALL_PACKAGES` is
  used only to hand the downloaded official update to Android's installer
  (Android always asks you to confirm). `SYSTEM_ALERT_WINDOW` ("Display over
  other apps") is used only so Android allows Controlatron to reopen itself
  after the update; the app does not draw overlays.
- **No secrets in the repository.** Keystores, passwords and personal paths
  are excluded; see [SECURITY.md](SECURITY.md).

---

## 📄 License

**Controlatron Source-Available License v1.0** — © 2026 Mouhamed Dhia
Chemkhi (Xoventic). All rights reserved.

| You can | You cannot |
| --- | --- |
| ✅ Read and study the source code | ❌ Sell, rent or make money from it |
| ✅ Modify it for your own personal use | ❌ Publish or redistribute it or modified versions |
| ✅ Use official builds for personal use | ❌ Use it in any project/app/product not created by the owner |
| ✅ Link to this repository | ❌ Use it commercially or for a client |
| ✅ Keep credit to the owner | ❌ Claim it as your own or remove notices |

Full text: [LICENSE](LICENSE). Third-party open-source components remain
under their own licenses — see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## 👤 Owner

<div align="center">

### Mouhamed Dhia Chemkhi
**Developer & owner · Xoventic**

[![GitHub](https://img.shields.io/badge/GitHub-mdc385-181717?style=flat-square&logo=github)](https://github.com/mdc385)

All original code, artwork, icons, sounds, UI design and documentation in
this project belong to Mouhamed Dhia Chemkhi (Xoventic).

</div>

---

<div align="center">
<sub>Controlatron v9.12-rust · Made with Rust · <a href="README.ar.md">اقرأ بالعربية</a></sub>
</div>
