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
| Version | 8.1 (versionCode 36) |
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
signs and verifies `release/Controlatron-v8.1.apk`. Needs only the Android
SDK, build-tools and JDK 17 (no NDK, no Rust, no gcc, no Gradle).

## Status

This is the Java v8.1 app moved out of the private archive into the
repository. The Rust app in `R-Controlatron/` is at v9.14 and has the newer
feature set (mouse mode, 8 themes, 11 languages, in-app updates, diagnostics,
snooze, game presets, turbo, profiles, and more). Bringing this Java app to
the same feature set is the next step; both apps share the same `res/` and
`assets/` folders at the repository root.
