# Controlatron (normal Android app, Java)

The normal Android edition of Controlatron: a no-root Bluetooth HID gamepad
and mouse for Android, written in Java with Android Views and Canvas. No
native library is needed; `NativeCore.java` only uses the optional
`controlatron_core` library when present and falls back to Java otherwise.

| | |
| --- | --- |
| Folder | `Controlatron/` |
| Package | `com.mouha.switchpad` |
| App name | Controlatron |
| Language | Java (Android SDK only), min SDK 29, target SDK 36 |
| Version | 9.14-Java (versionCode 37) |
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
signs and verifies `release/Controlatron-v9.14.apk`. Needs only the Android
SDK, build-tools and JDK 17 (no NDK, no Rust, no gcc, no Gradle).

## Feature parity with R-Controlatron (in progress)

Done in 9.14-Java (stage 1):
- 8 themes with the same colours as R-Controlatron: Midnight, Ocean, Sakura,
  Forest, Daylight, Sunset, Grape, Carbon (AMOLED).
- Diagnostics card in Settings -> System: link state, PC, link time, latency,
  mode, report rate, reports sent, send failures and reconnects, plus
  Share diagnostics and Reset counters.
- Version 9.14-Java (versionCode 37).

Still missing compared with R-Controlatron 9.14-Rust:
- Mouse mode (touchpad and mouse HID report).
- In-app update check and install from GitHub releases.
- Idle snooze (stop reports and allow screen-off after no touch).
- Turbo auto-fire, button/stick/trigger swaps, menu on the left, haptic
  strength and length sliders.
- 11 languages (now English and Arabic only), crash recovery card, focus mode
  details, PC-has-no-Bluetooth help card, per-PC profile binding, Android 9
  support (min SDK is 29 here, 28 in R-Controlatron).

Both apps share `res/` and `assets/` at the repository root.
