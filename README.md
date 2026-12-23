<div align="center">

<img src="res/drawable-nodpi/app_icon.png" alt="Controlatron" width="150" />

# Controlatron

**Turn your Android phone into a fast, no-root Bluetooth HID gamepad and mouse — owned by you.**

This repository holds two apps: **Controlatron** (normal Android app, Java) and **R-Controlatron** (Rust).

[![Latest release](https://img.shields.io/badge/release-v9.14--rust-6C5CE7?style=for-the-badge&logo=github)](https://github.com/mdc385/Controlatron/releases/tag/v9.14-rust)
[![Platform](https://img.shields.io/badge/Android-9%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-download)
[![Engine](https://img.shields.io/badge/engine-Rust%20%C2%B7%20tiny--skia%20%C2%B7%20rustybuzz-FF7043?style=for-the-badge&logo=rust&logoColor=white)](docs/ARCHITECTURE.md)
[![No root](https://img.shields.io/badge/root-not%20needed-00B894?style=for-the-badge&logo=android&logoColor=white)](#-faq--troubleshooting)
[![No PC app](https://img.shields.io/badge/PC%20app-not%20needed-0984E3?style=for-the-badge&logo=windows&logoColor=white)](#-bluetooth-hid-link)
[![Languages](https://img.shields.io/badge/languages-11-00B894?style=for-the-badge&logo=googletranslate&logoColor=white)](#-languages)
[![License](https://img.shields.io/badge/license-Source--Available%20%C2%B7%20No%20Resale-E17055?style=for-the-badge)](LICENSE)
[![Owner](https://img.shields.io/badge/owner-Mouhamed%20Dhia%20Chemkhi%20%C2%B7%20Xoventic-2D3436?style=for-the-badge)](https://github.com/mdc385)

**English** · [العربية](README.ar.md)

</div>

---

## 📑 Contents

- [Preview](#-preview)
- [What is Controlatron?](#-what-is-controlatron)
- [Quick start](#-quick-start)
- [Download](#-download)
- [Features](#-features)
- [FAQ & troubleshooting](#-faq--troubleshooting)
- [Privacy & security](#-privacy--security)
- [Architecture](#-architecture)
- [Build from source](#-build-from-source)
- [Ideas for future releases](#-ideas-for-future-releases)
- [License](#-license)
- [Owner](#-owner)

---

## 📸 Preview

<div align="center">
<table>
<tr>
<td align="center"><img src="docs/images/screenshots/pad.png" alt="Pad screen" width="420" /><br/><b>🎮 Pad</b><br/><sub>Console-style gamepad, pixel-matched to Java v8.1</sub></td>
<td align="center"><img src="docs/images/screenshots/menu.png" alt="Side menu" width="420" /><br/><b>📂 Menu</b><br/><sub>Link status, paired PCs and settings</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/screenshots/themes.png" alt="Themes" width="420" /><br/><b>🎨 Themes</b><br/><sub>8 gradient themes</sub></td>
<td align="center"><img src="docs/images/screenshots/feel.png" alt="Feel settings" width="420" /><br/><b>🎛️ Feel</b><br/><sub>Deadzone, curves, swaps and report rate</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/screenshots/languages.png" alt="Language grid" width="420" /><br/><b>🌍 Languages</b><br/><sub>11 languages including full Arabic RTL</sub></td>
<td align="center"><img src="docs/images/screenshots/system.png" alt="System tab" width="420" /><br/><b>⚙️ System</b><br/><sub>Startup, snooze, profiles and about</sub></td>
</tr>
</table>
</div>

> Screenshots come from the Android emulator (API 35, 2400×1080).

---

## ✨ What is Controlatron?

Controlatron turns an Android phone into a wireless **Bluetooth HID controller
and mouse** that a PC, laptop, Android TV or emulator sees as a normal device.
There is **no PC program, no driver and no root** on the phone.

The whole interface — pad, mouse, menus, settings and text — is drawn in Rust
with `tiny-skia` and shaped with `rustybuzz`. There is no Java UI framework, no
WebView, no ads, no accounts and no trackers. The pad is a line-for-line port
of the original Java v8.1 design, checked against it pixel by pixel.

<table>
<tr>
<td width="33%" valign="top">

### 🎮 Real HID gamepad + mouse
One Bluetooth HID device with two collections: a gamepad (report ID 1, 7-byte
frozen layout, rumble output, feature report 3) and a mouse (report ID 2).
Windows, Linux, macOS and Android TV use it with no extra software.

</td>
<td width="33%" valign="top">

### ⚡ Low latency
125 / 250 / 500 Hz report rate, 2–8 ms report pacing, cached pad layer and
dirty-region redraws. Stick movement is sent on change, buttons go out at
once, and mouse moves are merged and sent up to 200 times per second.

</td>
<td width="33%" valign="top">

### 🎨 Made to look good
8 gradient themes, Nintendo / Xbox / PlayStation button styles, matching
sticks, vector icons and 3D buttons that tilt toward your finger.

</td>
</tr>
<tr>
<td valign="top">

### 🕹️ Tuned for every game
8 presets — Default, FPS, Racing, Casual, Fighting, Retro, MOBA and
Platformer — change stick feel, deadzone, curve, swaps and report rate in one
tap.

</td>
<td valign="top">

### 🌍 11 languages
العربية · English · 中文 · Español · Français · Deutsch · Português ·
Русский · Türkçe · Italiano · Nederlands. Arabic is fully right-to-left,
with a calligraphic splash screen.

</td>
<td valign="top">

### 🔄 Updates inside the app
A yellow `!` badge appears when a new release is ready. One tap downloads the
APK that matches the installed build (universal, arm64 or armv7), then opens
the Android installer and reopens the app.

</td>
</tr>
</table>

---

## 📦 Two editions in one repository

| Folder | App | Built with | Package |
| --- | --- | --- | --- |
| `Controlatron/` | **Controlatron** (normal Android app) | Java + Android Views, no native library | `com.mouha.switchpad` |
| `R-Controlatron/` | **R-Controlatron** (Rust app) | Rust + tiny-skia, small Java bridge | `com.mouha.switchpad.rust` |

Both apps install side by side. `res/` and `assets/` at the repository root
are shared. Releases keep separate tags: `vX.Y-rust` for R-Controlatron and
`vX.Y` for Controlatron. R-Controlatron v9.14 has all the features below;
the Java Controlatron app has its own folder and build script and is being
brought up to the same feature set.

`Testaron/` is a Windows test bench (Rust, Win32) for both apps. It reads the
gamepad report of Controlatron and the gamepad + mouse reports of
R-Controlatron, and uses the same 8 themes and the same two languages (English,
Arabic).

---

## 🚀 Quick start

1. **Install** the APK for your phone from [Download](#-download).
2. Open Controlatron and allow **Nearby devices / Bluetooth**.
3. Tap **PAIR A PC** in the side menu.
4. On the PC open **Bluetooth & devices → Add device** and pick **Controlatron**.
5. That is it — the gamepad is ready. Next time it reconnects by itself.

**You need:** an Android 9 (API 28) or newer phone with Bluetooth, and a PC or
host that accepts Bluetooth HID devices. A desktop PC without Bluetooth works
with a USB Bluetooth dongle (Windows has the driver built in).

---

## 📥 Download

Get the latest APKs from the [**v9.14-rust release**](https://github.com/mdc385/Controlatron/releases/tag/v9.14-rust).
Every release ships **three signed APKs**:

| APK | Native libraries | Use it on |
| --- | --- | --- |
| [**R-Controlatron-v9.14.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.14-rust/R-Controlatron-v9.14.apk) | `arm64-v8a` + `armeabi-v7a` + `x86_64` | Any phone or emulator — **recommended** |
| [**R-Controlatron-v9.14-arm64.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.14-rust/R-Controlatron-v9.14-arm64.apk) | `arm64-v8a` | Modern 64-bit phones (smaller download) |
| [**R-Controlatron-v9.14-armv7.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.14-rust/R-Controlatron-v9.14-armv7.apk) | `armeabi-v7a` | Older 32-bit phones |

Each APK is signed (v1 + v2 + v3) with the Controlatron release key and
aligned with `zipalign -P 16`.

**Requirements:** Android 9 (API 28) or newer, Bluetooth, and a PC or
console-style device that accepts Bluetooth HID controllers.

### Install

1. Download the APK for your phone (or the universal one if unsure).
2. Open it on the phone and allow installing from this source.
3. Launch **Controlatron**, allow the Nearby devices / Bluetooth permission.
4. Press **PAIR A PC**, then pair **"Controlatron"** from the PC's Bluetooth
   settings. It reconnects automatically next time.

> **Coming from v9.2 or older:** v9.3 and newer use a new signing key. Remove
> the old app once, then install the new APK. Later updates work normally; if
> the key ever changes again, the updater saves the new APK to Downloads and
> offers to remove the old version.

### New in v9.14

- **New name for the Rust app**: it is now called **R-Controlatron** (launcher label, splash wordmark, settings header and About row). The Bluetooth device name stays **Controlatron**, so paired PCs keep working.
- **Two folders**: the Rust app lives in `R-Controlatron/` and the normal Java Android app lives in `Controlatron/` (source, manifest, build script, pure Java APK). `res/` and `assets/` stay shared at the repository root.
- **Separate update channels**: the R-Controlatron updater reads the GitHub release list and picks the newest tag ending with `-rust`, so Controlatron (Java) releases in the same repository never break its updates.
- **Version 9.14-Rust, versionCode 20.**

Older changes are listed in [CHANGELOG.md](CHANGELOG.md).

---

## 🧩 Features

### 🎮 Pad
- 18 controls: A/B/X/Y, D-pad, L/R, ZL/ZR, L3/R3, PLUS, MINUS, HOME,
  CAPTURE and MENU, with two analog sticks.
- Multi-touch with one finger per control — a second finger cannot steal a
  stick or button.
- Mobile sticks (base follows the finger inside a limit circle) or fixed
  sticks; adjustable travel, knob travel and deadzone.
- MENU button can sit on the left for left-handed or right-handed use.
- Pad, stick, button and menu button sizes are adjustable.
- **Edit layout**: drag any button to move it; controls snap to a 5 % grid so
  they line up cleanly. Select a control and use − / + to resize it alone.
  Reset the layout in one tap.
- Focus mode hides non-essential controls for a clean screen.

### 🖱️ Mouse mode
- Use the phone as a standard Bluetooth HID mouse on the same link, with no
  app or driver on the PC. Turn it on in **Settings → Feel → Mouse mode**.
- One-finger drag moves the cursor; tap is left click; two-finger drag
  scrolls; two-finger tap is right click. Big **LEFT CLICK**, **MIDDLE CLICK**
  and **RIGHT CLICK** buttons hold the mouse buttons down.
- Mouse speed 40–200 %, scroll speed 20–300 %, and invert scroll.
- Switching between mouse and controller mode reconnects the HID link
  automatically — no need to remove and pair the phone again.

### 🎨 Look
- 8 gradient themes with visible colour swatches: Midnight, Ocean, Sakura,
  Forest, Daylight, Sunset, Grape and Carbon.
- Nintendo, Xbox and PlayStation button faces and labels, with automatic or
  overridden stick style.
- 3D menu and settings buttons with a press animation that tilts toward the
  finger; optional 3D pad buttons (experimental).
- Adjustable button size, pad scale and UI scale.

### 🎛️ Feel
- Deadzone 0–30 % and 4 response curves: Linear, Precision, Responsive,
  Turbo.
- Invert X / Invert Y, swap A/B and X/Y, swap L/R and ZL/ZR, swap sticks.
- Report rate: 125 Hz, 250 Hz or 500 Hz.
- Touch haptics with strength (20–100 %) and length (5–60 ms), PC rumble to
  phone vibration, and a **Test vibration** button.
- Turbo (auto-fire) for A/B/X/Y with adjustable speed.
- 8 game presets: Default, FPS, Racing, Casual, Fighting, Retro, MOBA,
  Platformer.

### 🔄 Updates
- Quiet check on each app start against the latest GitHub release; a failed
  check never interrupts play. There is no background download.
- **Update available** shows the new version and APK type (`universal`,
  `arm64` or `armv7`), with a yellow `!` badge and the release notes. While
  checking or downloading, a loading ring in the theme colour spins in the
  row.
- The app detects which APK is installed now and downloads the same type for
  the new version. Progress is shown in the row.
- When the file is ready, Android asks you to confirm the install. After the
  install the app reopens by itself.
- **Check for updates** re-checks at any time; **Up to date** means you have
  the newest release.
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
- 11 languages with instant switching and full RTL for Arabic.
- Keep screen on, menu side, show splash screen, replay tutorial.
- **Snooze when idle**: off after 1–30 minutes without touch (5 minutes by
  default). The app sends a neutral report once, stops input reports, dims
  the screen and wakes on a tap. While snoozed it also lets the screen turn
  off by the phone's own timeout. Saves battery when you put the phone down.
- **Diagnostics**: link state, connected PC, link time, latency, mode,
  report rate, reports sent, send failures and reconnects, with **Share
  diagnostics** (plain-text report for support) and **Reset counters**.
- Device profiles: 5 slots; a slot saved while a PC is connected remembers
  that PC and loads by itself when that PC connects again. Tap a name to
  rename it, or Del to remove it.
- About: developer **Mouhamed Dhia Chemkhi**, publisher **Xoventic** and
  version.

### 🔗 Bluetooth HID link
- Registers as a Bluetooth HID device, becomes discoverable for pairing and
  reconnects to the paired PC automatically.
- **Only paired (bonded) devices** are accepted. A non-bonded device is
  disconnected at once, and manual connect requests are checked for a valid
  address and bond state.
- Sends the frozen 7-byte gamepad report (same axis math, deadzone and curve
  as the legacy native core) at the chosen rate, with a 1 s heartbeat; mouse
  reports use the 4-byte mouse collection.
- Push buttons bypass the rate limit.
- PC rumble output report drives the phone vibration motor.
- Clear link states in the menu: starting, ready, connected, disconnected,
  Bluetooth off, permission needed, retrying.
- Fast reconnect: 250 ms retry after a drop and 2.5 s watchdogs; the app also
  recovers by itself when Bluetooth is turned off and on.
- **Allow Bluetooth permission** button in the side menu when Android blocks
  the Nearby devices prompt; after two denials it opens the app settings page.
- **PC has no Bluetooth?** button in the side menu opens a help card: use a
  USB Bluetooth dongle (Windows has the driver built in, no software needed),
  then pair Controlatron from Windows Bluetooth settings.

### 🩹 Stability and performance
- Crash handler: an error writes a log file, and the next start shows a
  short card that says the app recovered and where the log is. Java errors
  are logged the same way; the card can share the log with Android's share
  sheet.
- Report sender reuses its buffers, so no memory is allocated per report.
- Frame pacing is 60 fps for menus (about 120 fps before) and slower when
  snoozed, so old phones run cooler and the battery lasts longer.

### 🌍 Languages
| | | | |
| --- | --- | --- | --- |
| 🇸🇦 العربية (RTL) | 🇬🇧 English | 🇨🇳 中文 | 🇪🇸 Español |
| 🇫🇷 Français | 🇩🇪 Deutsch | 🇵🇹 Português | 🇷🇺 Русский |
| 🇹🇷 Türkçe | 🇮🇹 Italiano | 🇳🇱 Nederlands | |

Arabic text is shaped and laid out right-to-left in Rust; Chinese uses
bundled Noto Sans SC subsets, and Cyrillic uses a system font fallback.

---

## ❓ FAQ & troubleshooting

**The PC does not see "Controlatron".**
Tap **PAIR A PC** on the phone so it becomes discoverable. On Windows open
**Settings → Bluetooth & devices → Add device → Bluetooth** and choose
**Controlatron**. For a desktop without Bluetooth, plug in a USB Bluetooth
dongle first.

**The cursor moves by itself on the PC.**
This was fixed in v9.11 with one composite HID descriptor. If an old pairing
still shows the problem, remove **Controlatron** from the PC's Bluetooth
settings and pair it again (Windows keeps the old descriptor for a device
that is already paired).

**The mouse is not smooth or feels slow.**
Raise **Mouse speed** or **Scroll speed** in Settings → Feel. Keep the phone
within a few metres of the PC and avoid USB 3 hubs near the dongle, which can
add Bluetooth noise.

**The connection drops or does not come back.**
The app retries automatically every 250 ms and re-registers the HID device
after repeated failures. Turn Bluetooth off and on if the link is stuck, or
tap the PC in the menu's **Paired PCs** list. Keep the phone and PC close.

**Vibration does not work.**
Check that **Touch haptics** is on and **Haptic strength** is high in
Settings → Feel, then tap **Test vibration**. v9.14 uses the touch usage
channel and falls back to a view haptic tick on phones that block the
vibrator call. PC rumble follows the same path.

**The app looks frozen after a while.**
That is **Idle snooze**. Tap the screen to wake it. Change the time or turn
it off in Settings → System.

**"Update needs a fresh install".**
The new release uses a different signing key. The APK is in Downloads; tap
the row, confirm the removal of the old app, then install the new APK from
Downloads.

**The update fails or stays at 0 %.**
Check the internet connection and tap the row again. Allow **Install unknown
apps** and **Display over other apps** for Controlatron when Android asks.

**A button is not where I want it.**
Open **Settings → Pad → Edit layout**, drag the control (it snaps to the
grid), use − / + to resize it, or tap **Reset layout**.

**The connection has a problem and I want to report it.**
Open **Settings → System → Diagnostics**, tap **Share diagnostics** and send
the text report to the developer. It lists the link state, PC name, link
time, latency, mode, report rate and counters. No personal data is included.

---

## 🔐 Privacy & security

- **Network only for updates.** The app contacts `api.github.com` over HTTPS
  to read the latest release and downloads the APK from GitHub over HTTPS.
  There is no other network code. Cleartext traffic is disabled in the
  manifest.
- **Strict update URLs.** The check and download accept only HTTPS URLs on
  GitHub hosts (`github.com`, `api.github.com` and GitHub's content CDN),
  checked before the request and again after every redirect.
- **APK verification.** The downloaded file must have the Controlatron
  package name and a valid signer before it is handed to Android's
  `PackageInstaller`. A wrong package or a file without a valid signer is
  rejected and deleted. Android also verifies the signature at install time.
- **Safe Bluetooth link.** The HID device accepts only paired (bonded)
  devices and disconnects anything else at once. Report requests from the PC
  are limited in size and only the identity feature report is answered.
- **No accounts, ads, analytics or trackers.**
- **Local settings.** Settings are saved in the app's private data folder
  (`controlatron-rust.cfg`).
- **Installer and reopen permissions.** `REQUEST_INSTALL_PACKAGES` is used
  only to hand the downloaded official update to Android's installer (Android
  always asks you to confirm). `SYSTEM_ALERT_WINDOW` ("Display over other
  apps") is used only so Android allows Controlatron to reopen itself after
  the update; the app does not draw overlays.
- **No secrets in the repository.** Keystores, passwords and personal paths
  are excluded; see [SECURITY.md](SECURITY.md).

---

## 🏗️ Architecture

```text
┌──────────────────────────────────────────────────────────────────────┐
│                    R-Controlatron app (Rust)                         │
│  R-Controlatron/controlatron/src                                     │
│                                                                      │
│  lib.rs       NativeActivity loop, input routing, snooze, redraw     │
│  config.rs    settings, 8 themes, 8 presets, cfg file                │
│  geom.rs      pad geometry (Java v8.1 formulas)                      │
│  art.rs       embedded PNG artwork                                   │
│  text.rs      rustybuzz + fontdue: Arabic, CJK, Cyrillic, labels     │
│  input.rs     hit tests, sticks, finger ownership, press offset      │
│  pad.rs       cached static pad layer + dynamic overlay              │
│  mouse.rs     touchpad, buttons, wheel and cursor deltas             │
│  ui.rs        side menu, 4 settings tabs, vector icons, spinner      │
│  hid.rs       gamepad 7-byte report encoder + haptic JNI             │
│  update.rs    update state shown in Settings → System                │
│  platform.rs  fullscreen / keep screen on JNI calls                  │
│  i18n.rs      11-language string tables                              │
└───────────────┬──────────────────────────────────────────────────────┘
                │ JNI
┌───────────────▼──────────────────────────────────────────────────────┐
│  HidBridge.java   BluetoothHidDevice · sender thread · rumble        │
│                   composite descriptor: gamepad ID 1 + mouse ID 2    │
│  UpdateBridge.java  GitHub check/download · APK check · installer    │
│  UpdateActivity.java  install result receiver · relaunch             │
└───────────────┬──────────────────────────────────────────────────────┘
                │ Bluetooth HID (report 1: 7 bytes, report 2: 4 bytes)
             PC / game
```

### Repository layout

```text
Controlatron/
├── Controlatron/              normal Android app (Java, no native library)
│   ├── AndroidManifest.xml    com.mouha.switchpad, label Controlatron
│   ├── build.ps1              builds Controlatron-vX.Y.apk
│   ├── src/…/                 MainActivity, SplashView, Strings, NativeCore
│   └── tools/ApkPacker.java   APK packer for the Java build
├── R-Controlatron/            Rust app
│   ├── AndroidManifest.xml    com.mouha.switchpad.rust, label R-Controlatron
│   ├── build.ps1              builds universal + arm64 + armv7 APKs
│   ├── android/…/             HidBridge.java, UpdateBridge.java, UpdateActivity.java
│   └── controlatron/          Rust crate (src/, Cargo.toml)
├── Testaron/                  Windows test bench (Rust, Win32) for both apps
│   ├── build.ps1              builds Testaron.exe (GNU gcc or MSVC)
│   ├── src/main.rs            HID gamepad + mouse reader, 8 themes, AR/EN
│   └── README.md
├── res/                       shared Android resources (icons, fonts, sounds)
├── assets/                    shared assets (Roboto, Aref Ruqaa, icon art)
├── tools/                     icon, artwork and font-subset generators
├── docs/                      architecture, design, images
│   ├── ARCHITECTURE.md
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
powershell -NoProfile -ExecutionPolicy Bypass -File R-Controlatron\build.ps1
```

The script compiles the Rust crate for three ABIs, compiles the Java bridges
with `javac` + `d8`, links resources with `aapt2`, then packs, aligns
(`zipalign -P 16`), signs and verifies three APKs in `release/`:

- `R-Controlatron-v9.14.apk` (universal)
- `R-Controlatron-v9.14-arm64.apk`
- `R-Controlatron-v9.14-armv7.apk`

The normal Java app needs only the SDK (no NDK, no Rust, no gcc):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File Controlatron\build.ps1
```

It builds `Controlatron-v8.1.apk` into `release/`.

No Gradle is used.

---

## 🗺️ Ideas for future releases

These are ideas, not promises. The best next steps after phone testing:

- **Keyboard mode** — a third HID collection for typing and media keys, with
  a compact on-phone keyboard layout.
- **Per-game profiles** — load a preset for a game or window on the PC, not
  only for the connected PC.
- **One-tap reconnect** in the diagnostics card, and an option to keep the
  link open while the screen is off.
- **More stick caps and pad skins** — the artwork table is data-only; new
  caps are easy to add.
- **More languages** — the extra-language table only needs new text rows;
  languages with a Latin alphabet use the same fonts.

Done in recent releases: connection diagnostics, Italian and Dutch, auto
screen-off in snooze, and three more themes (v9.14).

Have a fix or an idea? Open an issue on GitHub.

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
<sub>Controlatron v9.14-rust · Made with Rust · <a href="README.ar.md">اقرأ بالعربية</a></sub>
</div>
