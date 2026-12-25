# Controlatron (normal Android app, Java)

The normal Android edition of Controlatron: a no-root Bluetooth HID gamepad
for Android, written in Java. The menu, the settings pages, the tutorial,
help and crash cards, the toast and the snooze pill are drawn on a Canvas
with the same design as R-Controlatron (drawer menu with 3D pill buttons,
4-tab settings: Pad / Look / Feel / System, theme rows with swatches). No
native library is needed; `NativeCore.java` only uses the optional
`controlatron_core` library when present and falls back to Java otherwise.

| | |
| --- | --- |
| Folder | `Controlatron/` |
| Package | `com.mouha.switchpad` |
| App name | Controlatron |
| Language | Java (Android SDK only), min SDK 28, target SDK 36 |
| Version | 9.21-Java (versionCode 44) |
| Build | `Controlatron/build.ps1` |

## Build

From the repository root (keystore `switchpad.keystore` and the password in
`SWITCHPAD_KS_PASS`):

```powershell
$env:SWITCHPAD_KS_PASS = '<keystore password>'
powershell -NoProfile -ExecutionPolicy Bypass -File Controlatron\build.ps1
```

The script compiles the shared `res/` resources, compiles the Java sources,
dexes them, packs `classes.dex` and the fonts from shared `assets/`, aligns,
signs and verifies `release/Controlatron-v9.21.apk`. Needs only the Android
SDK, build-tools and JDK 17 (no NDK, no Rust, no gcc, no Gradle).

## Feature parity with R-Controlatron

The Java app has the same features and the same UI design as R-Controlatron:
- 8 themes with the same colours.
- Turbo auto-fire (A/B/X/Y, 2–20 Hz), A/B/X/Y swap, stick swap, trigger swap,
  menu button on the left.
- Haptic strength (20–100 %) and length (5–60 ms) sliders.
- 11 languages (Arabic, English, Chinese, Spanish, French, German, Portuguese,
  Russian, Turkish, Italian, Dutch). Arabic is complete and RTL. The other
  languages use `LangTables.java`, generated from the Rust tables, for every
  shared label; Java-only screens show English there.
- Idle snooze (stops reports and shows the wake pill).
- In-app update from GitHub releases (tag `vX.Y`, asset `Controlatron-vX.Y.apk`).
- Crash log card, Share diagnostics, Reset counters, 8 game presets, 5 layout
  profiles with per-PC binding, first-run tutorial.

The Rust-design panels use `T.java`, a full 11-language text table generated
from the R-Controlatron i18n tables, with the same fonts (Roboto Medium/Black,
Tajawal for Arabic, Noto Sans SC for Chinese). The size/placement editor still
uses the Java edit bar on top of the pad.

Both apps share `res/` and `assets/` at the repository root; the launcher icon
lives in each app's own `res-icon/` folder. The default icon of both apps is
`assets/app_icon.jpg` (black gamepad on light grey), built by
`tools/make-icons.py`.
The small GUI icons (menu, settings tabs and rows, snooze pill) use the D2
icon set (d2lang/d2, icons.d2lang.com), stored in shared
`res/drawable-nodpi/d2_*.png`.
