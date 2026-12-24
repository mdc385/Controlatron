# Controlatron (normal Android app, Java)

The normal Android edition of Controlatron: a no-root Bluetooth HID gamepad
for Android, written in Java with Android Views and Canvas. No
native library is needed; `NativeCore.java` only uses the optional
`controlatron_core` library when present and falls back to Java otherwise.

| | |
| --- | --- |
| Folder | `Controlatron/` |
| Package | `com.mouha.switchpad` |
| App name | Controlatron |
| Language | Java (Android SDK only), min SDK 28, target SDK 36 |
| Version | 9.17-Java (versionCode 40) |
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
signs and verifies `release/Controlatron-v9.16.apk`. Needs only the Android
SDK, build-tools and JDK 17 (no NDK, no Rust, no gcc, no Gradle).

## Feature parity with R-Controlatron

The Java app has the same features as R-Controlatron 9.16:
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

Differences that stay: Java draws its UI with Android views instead of Rust,
so its animation timing can differ slightly. In the nine non-Arabic extra
languages, labels that exist only in Java show English (R-Controlatron has
full text for its own screens).

Both apps share `res/` and `assets/` at the repository root; the launcher icon
of each app (red #E01B24 for Controlatron, pure orange #FF8000 for R-Controlatron; same centered gamepad art, not zoomed) lives in
its own `res-icon/` folder.
