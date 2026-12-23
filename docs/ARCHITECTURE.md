# Controlatron Architecture

The repository holds two apps: `Controlatron/` (normal Android app in Java)
and `R-Controlatron/` (Rust app). They share `res/` and `assets/` at the
repository root and use separate release tags (`vX.Y` for Controlatron,
`vX.Y-rust` for R-Controlatron).

`Testaron/` is a Windows test bench (Rust, Win32) that reads the HID reports
of both apps: the 7-byte gamepad report and the 4-byte mouse report of
R-Controlatron. It uses the same 8 themes and the same two languages.

This document describes how R-Controlatron v9.14 (Rust) is organized and how
the pieces talk to each other.

## Overview

Controlatron is a single Android app (`com.mouha.switchpad.rust`) built with
no Gradle. The UI is drawn by a Rust crate into an `ANativeWindow` buffer,
and Bluetooth HID work goes through one small Java class (`HidBridge.java`)
compiled into `classes.dex`.

```text
NativeActivity (android-activity crate)
   └── controlatron-app (Rust cdylib -> libmain.so)
          ├── pad.rs      cached static pad + dynamic overlay
          ├── ui.rs       menu drawer + 4 settings tabs
          ├── text.rs     rustybuzz shaping + fontdue rasterization
          ├── input.rs    touch ownership and hit tests
          ├── mouse.rs    touchpad, click buttons, wheel and cursor deltas
          ├── hid.rs      gamepad 7-byte report encoder + haptic JNI
          ├── config.rs   settings, 8 themes, presets, idle snooze, cfg file
          ├── update.rs   GitHub update state shown in Settings → System
          ├── i18n.rs     9-language core table + theme/tutorial helpers
          └── i18n_extra.rs  Italian and Dutch strings
                 │ JNI (ClassLoader)
                 ▼
          HidBridge.java (classes.dex)
             ├── BluetoothHidDevice: registerApp, connect, sendReport, rumble
             ├── composite descriptor: gamepad ID 1 + mouse ID 2
             └── haptic with VibrationAttributes.USAGE_TOUCH
          UpdateBridge.java (classes.dex)
             ├── HTTPS GitHub check, pick APK by installed ABI, fast download
             └── APK package + signer check -> PackageInstaller -> UpdateActivity
```

## Source modules (`R-Controlatron/controlatron/src`)

| File | Responsibility |
| --- | --- |
| `lib.rs` | NativeActivity entry, event loop, input routing, config load/save, redraw scheduling |
| `config.rs` | `Config` struct, 8 themes, 8 game presets, idle snooze settings, layout, cfg file read/write |
| `geom.rs` | Pad geometry: control positions and sizes, same formulas as Java v8.1 `recompute()` |
| `art.rs` | Embedded PNG artwork (button faces, sticks, backgrounds) decoded once |
| `text.rs` | Text rendering: Roboto for Latin, Tajawal/Aref Ruqaa for Arabic, Noto Sans SC fallback for CJK, system fallback for Cyrillic |
| `input.rs` | Hit testing, floating sticks, deadzone snap, one finger per control |
| `pad.rs` | Static pad layer cached in a pixmap; per-frame redraw only for changed regions and pressed controls |
| `ui.rs` | Menu drawer, settings pages (Pad / Look / Feel / System), vector icons, update badge and spinner, diagnostics card, widgets, actions |
| `mouse.rs` | Mouse pad touch rules: one-finger cursor, clicks, two-finger scroll, wheel and report drain |
| `hid.rs` | Encodes the frozen 7-byte gamepad report (buttons, hat, axes with deadzone + curve, swaps), sends mouse reports and haptics, and tracks link time and reconnects for diagnostics |
| `platform.rs` | Immersive fullscreen through JNI (WindowInsetsController, cutout mode, legacy fallback) |
| `i18n.rs` | String tables for Arabic, English, Chinese, Spanish, French, German, Portuguese, Russian, Turkish, plus theme names and tutorials |
| `i18n_extra.rs` | Italian and Dutch strings keyed by the English UI text |
| `update.rs` | JNI wrapper for `UpdateBridge`: update state, version, progress and APK type shown in Settings → System |

## Rendering pipeline

1. `lib.rs` owns the window and one RGBA pixmap (screen size).
2. `pad.rs` renders the static pad once into a cache; each frame copies the
   cache and draws only dynamic parts (stick knobs, pressed buttons, edge
   flashes).
3. `ui.rs` draws the menu scrim and drawer above the pad when open; settings
   pages are drawn into the same pixmap.
4. The pixmap is pushed to the `ANativeWindow` buffer.
5. Frame pacing is 16 ms while something moves (about 60 fps) and slower when
   snoozed; redraws are requested on input, animation or config change.

## Text pipeline

- `rustybuzz` shapes strings (Arabic joining, bidi runs, RTL alignment).
- `fontdue` rasterizes glyphs into a glyph cache.
- Fonts:
  - `assets/Roboto-Medium.ttf`, `assets/Roboto-Black.ttf` — Latin UI and pad labels
  - `res/font/tajawal_regular.ttf`, `res/font/tajawal_bold.ttf` — Arabic UI
  - `assets/ArefRuqaa-Bold.ttf` — Arabic splash calligraphy
  - `res/font/notosanssc_regular.ttf`, `res/font/notosanssc_bold.ttf` — Chinese UI subsets
- Chinese subsets are rebuilt with `tools/update-cjk-fonts.py` after UI text
  changes.

## Bluetooth HID bridge

- `R-Controlatron/android/com/mouha/switchpad/rust/HidBridge.java` is loaded with the
  activity's class loader (not the boot class loader).
- It registers an SDP record with one composite descriptor:
  - gamepad input report ID 1 (7 bytes: buttons/hat + 4 axis bytes + padding)
  - mouse input report ID 2 (4 bytes: buttons + dx + dy + wheel)
  - output report ID 2 in the gamepad collection (rumble: left/right motor)
  - feature report ID 3 (16-byte identity used by the Windows shim)
- A sender thread enforces the chosen rate (125/250/500 Hz) for the gamepad;
  mouse moves merge in the pending slot and go out at up to about 200 Hz.
  A 1 s heartbeat keeps the link alive.
- The bridge handles runtime permissions, discoverable mode, auto-connect to
  bonded devices only, fast reconnect (250 ms retry, 2.5 s watchdogs) and PC
  rumble -> phone vibration through the touch usage channel.
- Rust maps pad state to report bits in `hid.rs` (same bit layout and axis
  math as the original Java v8.1 design).

## Diagnostics and snooze

- `Settings → System → Diagnostics` shows the link state, connected PC,
  link time (measured in `hid.rs` from the moment the link comes up), latency
  from `HidBridge.latencyMs()`, mode, report rate, reports sent, send
  failures and reconnects (`HidBridge.reconnects()`, raised on each link
  loss before the automatic reconnect).
- **Share diagnostics** builds a plain-text report in `lib.rs` and opens
  Android's share sheet through `HidBridge.shareText()`; **Reset counters**
  calls `HidBridge.resetStats()`.
- In idle snooze the app releases the keep-screen-on flag
  (`platform.rs apply_keep_screen_on(false)`), so Android can turn the
  screen off with its own timeout; touch wakes the pad and sets the flag
  again when `Keep screen on` is enabled.

## In-app update

- `UpdateBridge.java` runs a quiet check on each app start against
  `api.github.com/repos/mdc385/Controlatron/releases/latest`.
- It compares the release tag with the installed `versionName` by number.
  If the release is newer, it reads the installed APK's `lib/` entries to
  see which build this phone has:
  - `lib/arm64-v8a/` and `lib/armeabi-v7a/` -> universal APK
  - only `lib/arm64-v8a/` -> `-arm64.apk`
  - only `lib/armeabi-v7a/` -> `-armv7.apk`
- The Settings → System row shows `Update available <tag> · <type>`.
- On tap, the bridge checks the `REQUEST_INSTALL_PACKAGES` permission
  (opens Android's "Install unknown apps" screen for the app if needed) and
  the `SYSTEM_ALERT_WINDOW` permission (opens "Display over other apps";
  Android 15+ needs it because the app process is gone when the install
  ends and background activity starts are blocked), downloads the chosen APK
  to the app cache with progress, checks the size, and commits a
  `PackageInstaller` session.
- The session status receiver is an invisible `UpdateActivity` (activity
  PendingIntent). Android 10+ blocks activity starts from background
  broadcasts, but the installer is on screen when it sends this
  PendingIntent (the creator opts in with
  `setPendingIntentCreatorBackgroundActivityStartMode`), so the activity may
  start: it opens Android's confirmation dialog (`STATUS_PENDING_USER_ACTION`),
  records failures, and relaunches Controlatron after the install
  (`STATUS_SUCCESS`). The relaunch on `STATUS_SUCCESS` relies on the granted
  `SYSTEM_ALERT_WINDOW` permission on Android 15+.

## Storage

Settings live in the app's private files folder as a plain key=value file
(`controlatron-rust.cfg`). The updater keeps the last check time in a small
private SharedPreferences file. No database, no account.

## Build pipeline (`R-Controlatron/build.ps1`)

1. `cargo build --release` for `aarch64-linux-android`,
   `armv7-linux-androideabi`, `x86_64-linux-android` (linker = NDK clang).
2. `javac` + `d8` compile `HidBridge.java` into `classes.dex`.
3. `aapt2 compile` + `aapt2 link` build the base APK with
   `R-Controlatron/AndroidManifest.xml`, shared root `res/`, min SDK 29, target SDK 36.
4. For each variant, `jar uf0` adds `classes.dex` and the selected
   `lib/<abi>/libmain.so`, then `zipalign -P 16` and `apksigner sign`
   (v1 + v2 + v3) sign it.
5. The script verifies the signature and checks that each APK contains
   exactly the expected native libraries.

Variants: universal (`arm64-v8a`, `armeabi-v7a`, `x86_64`),
`arm64` (`arm64-v8a`) and `armv7` (`armeabi-v7a`).

## Older versions

The Java v8.1 edition, the old native cores and the Windows test tools are
kept private on the owner's machine. They are not part of this repository and
not published. Only the v9.0 Rust app is published.
