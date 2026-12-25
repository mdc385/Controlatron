# Changelog

All notable releases of Controlatron. Download the APKs from
[GitHub Releases](../../releases).

## v9.26 - 2026-12-25

Both apps (Controlatron 9.26-Java, versionCode 49; R-Controlatron 9.26-Rust,
versionCode 28).

- **Only 5 languages**: Arabic, English, Chinese, Spanish and French stay.
  German, Portuguese, Russian, Turkish, Italian and Dutch are removed from
  both apps (picker, config and translation tables). An old saved setting for
  a removed language opens in English.
- The translation tables for the removed languages were deleted, so the
  R-Controlatron APK and the Java app are smaller.
- Tutorial text now says 5 languages.

## v9.25 - 2026-12-25

Both apps (Controlatron 9.25-Java, versionCode 48; R-Controlatron 9.25-Rust,
versionCode 27).

- Removed the side scroll bar that v9.24 added to the menu and the settings.
  The GUI polish from v9.24 stays (taller rows, wider padding, bigger section
  headers).

## v9.24 - 2026-12-25

Both apps (Controlatron 9.24-Java, versionCode 47; R-Controlatron 9.24-Rust,
versionCode 26).

- **Removed the experimental "3D buttons" feature** from both apps: the
  toggle, the hint and the separate drawing code are gone.
- **Removed old unused Java menu/settings code**: about 2,400 lines of the old
  view-based panels that were never shown (the app uses the canvas UI).
- **GUI polish in both apps**:
  - taller rows and larger touch targets: list rows 54 -> 58 dp, info rows
    50 -> 54 dp, choice rows 66 -> 70 dp, action buttons 50 -> 54 dp;
  - more horizontal padding in rows (14 -> 16 dp);
  - section headers are larger (12.5 -> 13.5 dp) with more space above;
  - a slim scroll bar shows in the menu and in settings when the list scrolls.
- **Version text fixed**: the R-Controlatron About screen showed 9.13-Rust
  and Controlatron showed 9.21-Java; both now show 9.24.

## v9.23 - 2026-12-25

Both apps (Controlatron 9.23-Java, versionCode 46; R-Controlatron 9.23-Rust,
versionCode 25).

- **Launcher icon no longer zoomed**: `tools/make-icons.py` keeps a safe
  margin in the adaptive foreground (art 300 px in the 432 px layer) and
  centers the art at 448 px on the 512 px legacy icon. Both apps use the
  rebuilt icons.
- **GUI icons**: the D2 icons are drawn 10% smaller (factor 1.12; Java
  half = size * 0.56), so they fit inside their rows.
- **Settings and layout survive updates and restarts**:
  - Controlatron (Java): `loadConfig` now reads `active_profile` and
    `settingszoom` (they were always reset to Default / 130), and `onPause`
    saves the config.
  - R-Controlatron: fixed the config reader that skipped every key starting
    with `l`, so `lang=` was ignored and the language reset on every start.
    The config is also saved on Destroy and after 150 ms (was 350 ms).
- **Max refresh rate and smoother frame loop**: both apps ask the window for
  the highest refresh mode the display reports (`preferredDisplayModeId`),
  on start and on resume. The R-Controlatron draw loop polls at 6 ms
  (was 16 ms).
- **Smaller R-Controlatron APKs**: native libraries are compressed inside
  the APK (the manifest already extracts them), and the universal APK ships
  arm64-v8a + armeabi-v7a only. Universal 16.2 -> 7.7 MB, arm64 6.6 ->
  4.7 MB, armv7 6.3 -> 4.7 MB. A separate x86_64 test APK is built into
  `R-Controlatron/build/` for the emulator and is not released.

## v9.22 - 2026-12-25

Both apps (Controlatron 9.22-Java, versionCode 45; R-Controlatron 9.22-Rust,
versionCode 24).

- **D2 icons in the GUI**: the small icons in the menu, the 4 settings tabs,
  the settings rows and the snooze pill now use artwork from the D2 icon set
  (d2lang/d2, icons.d2lang.com). The PNGs live in shared
  `res/drawable-nodpi/d2_*.png`, so Java and R-Controlatron show the same
  icons. The launcher icon stays `assets/app_icon.jpg` (unchanged from 9.21).
  Mapping: Pad = tech/048-gamepad, Look = essentials/004-picture,
  Feel = essentials/178-controls, System = essentials/032-settings-1,
  Settings = essentials/204-settings, Pair = essentials/317-bluetooth,
  Update = essentials/095-download, Vibrate = tech/052-smartphone-3,
  Snooze = essentials/226-alarm clock, Help = essentials/061-info.
- `THIRD_PARTY_NOTICES.md` lists the D2 icons.

## v9.21 - 2026-12-25

- **Default app icon changed**: both Controlatron (Java) and R-Controlatron now
  use `assets/app_icon.jpg` (black gamepad on a light grey background) as the
  launcher icon, full-bleed for both apps. The D2 gamepad artwork on red /
  orange is no longer used. `tools/make-icons.py` builds both icon sets from
  `assets/app_icon.jpg`.
- Version 9.21-Java, versionCode 44. R-Controlatron icon resources are
  updated (APK not rebuilt in this release).

## v9.20 - 2026-12-25

Controlatron (Java edition) now uses the same UI design as R-Controlatron.

- **Rust-design panels in Java**: the drawer menu, the 4-tab settings page
  (Pad / Look / Feel / System), theme rows with swatches, preset grid,
  profile slots, language grid, help and crash cards, 4-step tutorial,
  toast and snooze pill are drawn on a Canvas with the same colours, sizes,
  fonts and 3D buttons as R-Controlatron.
- **Full 11-language text table** (`T.java`, generated from the Rust i18n
  tables). Default language is Arabic, same as R-Controlatron.
- **Pad**: the menu button is now the raised 3D gradient disc of the Rust
  pad, and the default stick style follows R-Controlatron (PlayStation art,
  `stick_style_override = 2`). Splash timing matches the Rust splash.
- **New launcher icon**: the D2 icon set gamepad icon
  (d2lang/d2, icons.d2lang.com/tech%2F048-gamepad.svg) on the red background
  (#E01B24). R-Controlatron resources use the same artwork on pure orange
  (#FF8000). `tools/make-icons.py` builds both from `assets/icon_d2.png`.
- Version 9.20-Java, versionCode 43.

## v9.19 - 2026-12-24

Controlatron (Java edition) only.

- **Focus mode fix on Android 9 and 10**: the old code used an Android 11
  API only, so focus mode did nothing there. It now falls back to the legacy
  full-screen flags, and leaving focus mode restores the full-screen pad.
- **Snooze range**: "Snooze after" now goes 1-60 minutes like
  R-Controlatron (was 1-30).
- Version 9.19-Java, versionCode 42.

## v9.18 - 2026-12-24

Both apps (Controlatron 9.18-Java, versionCode 41; R-Controlatron 9.18-Rust,
versionCode 23).

- **New icons**: both apps use the same gamepad artwork
  (`assets/icon_nb.png`, dark body with cut-out cross and buttons) centered on
  a solid colour and not zoomed (artwork about 58% of the icon width).
  Controlatron: red #E01B24. R-Controlatron: pure orange #FF8000. Adaptive
  foreground uses the same artwork at 40% of the 108dp layer.
- `tools/make-icons.py` now builds both icons from `assets/icon_nb.png`.

## v9.17 - 2026-12-24

Controlatron (Java edition) only.

- **11 languages**: Arabic, English, Chinese, Spanish, French, German,
  Portuguese, Russian, Turkish, Italian, Dutch. Arabic is complete and RTL.
  The nine other languages use `LangTables.java` (generated from the Rust
  i18n tables) for shared labels and fall back to English on Java-only text.
  Chinese uses Noto Sans SC.
- **Android 9 (API 28) support**: minSdk 29 -> 28, legacy Downloads path for
  the updater, `WRITE_EXTERNAL_STORAGE` limited to API 28.
- **Crash recovery card**: after a crash the app opens with the same
  "Recovered from a crash" dialog as R-Controlatron, with Share crash log.
- Version 9.17-Java, versionCode 40.

## v9.16-rust - 2026-12-24

- **Mouse mode removed completely** from the Rust app, HidBridge, the HID
  descriptor, Testaron, strings and docs.
- **Clean HID gamepad descriptor**: the pointer and mouse collections are
  gone. Windows now sees a single game controller interface, so non-Steam
  games (DirectInput) can find the pad.
- **Rendering fixed**: every frame is rebuilt from the clean static layer
  (partial dirty rectangles were the source of torn bright patches and the
  blue box in snooze), the snooze overlay no longer corrupts the frame, and
  pad art is downscaled with an area filter (sharp icons instead of jagged
  nearest/bilinear).
- **New icon**: white gamepad on solid rusty orange (#C9530F), generated as
  vector art in `tools/make-icons.py`; per-app icon resources in
  `R-Controlatron/res-icon/`.
- Version 9.16-Rust, versionCode 22. APKs: `R-Controlatron-v9.16*.apk`.

## v9.16-java - 2026-12-24

First published Java release (tag `v9.16`, asset `Controlatron-v9.16.apk`).
- New icon: white gamepad on solid red (#E01B24), per-app `res-icon/`.
- Clean gamepad descriptor (same as Rust).
- New features matching R-Controlatron: turbo auto-fire, face/stick/trigger
  swaps, menu button on the left, haptic strength and length sliders, idle
  snooze with wake pill, in-app update from GitHub releases (UpdateBridge +
  UpdateActivity), crash recovery.
- Version 9.16-Java, versionCode 39.

## v9.15-rust - 2026-12-23

New icon for both apps: the same white gamepad on a solid black background.

### Changed
- Icon: the Controlatron and R-Controlatron launcher icon is now the same white gamepad on a solid black plate (#000000) instead of the orange gradient. `res/drawable/ic_launcher_bg.xml` is black too, so the adaptive icon background is black; the foreground gamepad art is unchanged. `tools/make-icons.py` regenerates every launcher size and both round icons; `docs/images/icon-preview.png` is updated.
- Version 9.15-Rust, versionCode 21. APKs: `R-Controlatron-v9.15*.apk`.

## v9.15-java (work in progress) - 2026-12-23

Same new icon as R-Controlatron (shared `res/`).

### Changed
- Icon: white gamepad on a solid black background, identical to R-Controlatron.
- Version 9.15-Java, versionCode 38. APK: `Controlatron-v9.15.apk`.

## Testaron 2.1 - 2026-12-23

Windows test bench updated for both apps, new theme design, repository clean-up.

### Testaron
- Supports **both editions**: Controlatron (Java, gamepad only) and R-Controlatron (Rust, gamepad + mouse collections). Matches all three HID product names (Nintendo Switch Pro Controller, Xbox Wireless Controller, DualSense Wireless Controller), "Wireless HID Gamepad" and the Bluetooth name "Controlatron".
- Reads the R-Controlatron **mouse report** (report id 2: buttons, X, Y, wheel) and shows it under the gamepad hex, with a live Mouse pill when only mouse reports arrive. The App row shows `Controlatron (Java)` or `R-Controlatron (Rust)` (the Rust app is recognised by its mouse collection).
- **New theme design**: same 8 themes and colours as Controlatron / R-Controlatron (Midnight, Ocean, Sakura, Forest, Daylight, Sunset, Grape, Carbon) with the same surface, border, text, muted and on-accent rules. Header title is now TESTARON; 8 theme dots; texts name both apps.
- `Testaron/build.ps1` builds with mingw-w64 gcc when found, otherwise with Visual Studio 2022 C++ tools (MSVC target).

### Repository clean-up
- Public repository trimmed: internal work log and the internal development plan are no longer tracked (ignored and kept local only). Stale artifacts removed from the local release folder.
- README (English and Arabic), ARCHITECTURE and Testaron README updated for the two apps plus Testaron; repo layout and .gitignore tidied.

## v9.14-java (work in progress) - 2026-12-23

Stage 1 of bringing the normal Java app (`Controlatron/`) up to the R-Controlatron feature set.

### Added
- 8 themes with the same colours as R-Controlatron: Midnight, Ocean, Sakura, Forest, Daylight, Sunset, Grape, Carbon (AMOLED black, silver accent).
- Diagnostics card in Settings -> System: link state, connected PC, link time, latency, mode, report rate, reports sent, send failures and reconnects, with **SHARE DIAGNOSTICS** (text report through Android's share sheet) and **RESET COUNTERS**.
- `reconnects` counter, raised on each link loss before the automatic reconnect.

### Changed
- Version 9.14-Java, versionCode 37. APK: `Controlatron-v9.14.apk`. Build script `Controlatron/build.ps1`.

### Still missing (next stages)
- Mouse mode, in-app updater, idle snooze, turbo auto-fire, swaps, menu-left, haptic sliders, 11 languages, crash recovery card, Android 9 support, per-PC profile binding.

## v9.14-rust - 2026-12-23

Rust app renamed to R-Controlatron; repository split into Controlatron/ (Java) and R-Controlatron/ (Rust).

### Changed
- Renamed the Rust app display name to **R-Controlatron**: launcher label, splash wordmark, settings header breadcrumb, side menu footer and About row. Diagnostics report and share subject use the new name. The package stays `com.mouha.switchpad.rust` and the Bluetooth device name stays `Controlatron`, so paired PCs keep working.
- Repository layout: the Rust app moved from `app/` to `R-Controlatron/` (same folder depth, so the shared `res/` and `assets/` include paths still work). New folder `Controlatron/` holds the normal Java Android app: source, manifest, `build.ps1`, `tools/ApkPacker.java` and its own README. Shared `res/` and `assets/` stay at the repository root.
- R-Controlatron updater: reads `releases?per_page=20` and picks the newest release whose tag ends with `-rust`, so Controlatron (Java) releases in the same repository cannot break it. New-key APK file name is `R-Controlatron-<tag>.apk`.
- APK names: `R-Controlatron-v9.14.apk`, `R-Controlatron-v9.14-arm64.apk`, `R-Controlatron-v9.14-armv7.apk`.
- Controlatron (Java) build: pure Java APK (no native core, no gcc); `Controlatron/build.ps1` builds `release/Controlatron-v8.1.apk`. The Java app still has the v8.1 feature set; bringing it to parity with R-Controlatron is the next step.
- Version 9.14-Rust, versionCode 20.

## v9.13-rust - 2026-12-23

Three more themes, Italian and Dutch languages, connection diagnostics card, and screen-off in snooze.

### Added
- Themes: **Sunset** (warm amber), **Grape** (violet) and **Carbon** (AMOLED black with a silver accent). 8 themes in total, each with its swatch in Settings → Look. Theme names are translated in all 11 languages.
- Languages: **Italian** and **Dutch** (11 languages in total). They use a new table in `i18n_extra.rs` keyed by the English text, plus theme names, the 4 tutorial pages and the profile toasts.
- Diagnostics card in Settings → System: link state, connected PC, link time, latency, mode, report rate, reports sent, send failures and reconnects. **Share diagnostics** opens Android's share sheet with a plain-text report built in Rust; **Reset counters** zeroes the counters (and the reconnect counter in `HidBridge.resetStats()`).

### Changed
- Idle snooze now also saves screen power: while snoozed the app releases the keep-screen-on flag so Android can turn the screen off by its own timeout. A tap wakes the pad and turns the screen on again when Keep screen on is on. A second hint in Settings → System explains it.
- `HidBridge.java`: added `reconnects()` counter (raised on each link loss before the automatic reconnect) and `shareText(subject, text)` for the share sheet.
- `hid.rs`: tracks the connected-since time (`connected_secs()`), reads `reconnects()` and shares text through `HidBridge.shareText()`.
- Tutorial text now says 8 themes and 11 languages in every language.
- Version 9.13-Rust, versionCode 19.

## v9.12-rust - 2026-12-23

Faster in-app update, update alert and spinner, vector icons, idle snooze, stronger and safer connection, vibration fix.

### Changed
- Update: removed the automatic background update option. The in-app download uses a 128 KB buffer with buffered reading and a high-priority thread, so it runs faster on a good connection.
- Update row: a yellow `!` badge appears on the starting side when a new release is ready. While the app checks or downloads, an animated loading ring in the theme accent colour spins in the same place. The side menu Settings button also shows the yellow `!` badge.
- Icons: settings tabs (Pad, Look, Feel, System), menu buttons (Settings, Pair, Help), the update row and the Test vibration button now have small vector icons drawn with the theme colour.
- Idle snooze: after the chosen time (5 minutes by default, 1-30 minutes in Settings > System) with no touch and no held control, the app enters snooze: it sends neutral reports once, stops sending input reports, dims the screen and shows "Snooze - tap to wake". Tap to wake.
- Security: update check and download only allow HTTPS URLs on GitHub hosts (including GitHub's content CDN, also after redirects). The downloaded APK must have the Controlatron package name and a valid signer before it can be installed; a wrong package is rejected and removed. Cleartext traffic is disabled in the manifest.
- Bluetooth security and stability: HID connections are accepted only from bonded (paired) devices, `connectAddress` validates the address and bond state, host report requests are size-limited, and disconnect clears the send queues. Reconnect and register retries are faster (250 ms reconnect, 2.5 s watchdogs).
- Vibration fix: vibration now uses the touch usage channel (works with silent mode and Do Not Disturb), handles motors without amplitude control, uses a minimum length and falls back to a view haptic tick if the vibrator call fails. PC rumble uses the same fixed path.
- Version 9.12-Rust, versionCode 18.

## v9.11-rust - 2026-12-23

Mouse reliability and speed, mouse/controller HID reconnect, cleaner menu, visible theme swatches, directional 3D press, grid layout editor.

### Changed
- HID: one descriptor with gamepad report 1 and mouse report 2 (composite). Mode changes no longer re-register a different descriptor; `setMode` disconnects and reconnects the link, and the sender drops reports of the other mode. Fixes the cursor moving by itself on the PC while the app is a controller.
- Mouse: reports merged in Java (latest state, deltas and wheel summed) and capped at about 200 Hz so old moves never queue up (lag). Cursor sensitivity raised from 0.0015 to 0.0022 of the small screen side per touch pixel.
- Side menu: removed Pad and App quick-setting rows; Settings button remains.
- Theme picker: swatches get a 3 px accent ring, brighter gradient and centre dot.
- 3D press: pad 3D buttons tilt toward the touch point (input stores press offset per control); UI 3D buttons also tilt toward the finger.
- Layout editor: 5 % grid drawn and dragging snaps the control centre to grid points; offsets can reach +/-1000 per mille.
- Version 9.11-Rust, versionCode 17.

## v9.10-rust - 2026-12-22

Old orange icon restored and shorter app name.

### Changed
- Launcher icon back to the old white gamepad on the orange gradient plate
  (`#FF9600` to `#FF2E00`) from `assets/icon_glyph_src.png`. Rebuilt:
  adaptive foreground (`ic_launcher_fg.png`, 190 px art in the 432 px safe
  zone), `drawable/ic_launcher_bg.xml` gradient, `drawable-nodpi/app_icon.png`,
  mipmap `ic_launcher.png` / `ic_launcher_round.png` (48-192 px), and
  `assets/app_icon.png` + `app_icon_master.png`. `tools/make-icons.py` now
  draws the orange plate and cleans the glyph mask.
- App label in the manifest is `Controlatron` (was `Controlatron Rust`);
  `roundIcon` points to `@mipmap/ic_launcher_round`.
- Version 9.10-Rust, versionCode 16.

## v9.9-rust - 2026-12-22

Mouse mode fixes.

### Fixed
- Mouse cursor movement: reports are now sent urgent, in FIFO order, so there
  is no report-rate timer or pending-slot wait between touch and report.
- Slow drags no longer emit +-1 px jitter: the leftover fraction is kept and
  truncated, not rounded.
- Scroll gesture: one wheel notch per 7 % of the small screen side (at most 3
  notches per touch event) instead of a fixed 0.06 factor that produced dozens
  of notches per swipe and overflowed the report queue. The Scroll speed and
  Invert scroll settings still apply.
- The scroll gesture no longer redraws the whole mouse screen on every finger
  move (the pad down also skips the needless redraw), so the phone stays smooth.
- Cursor speed now scales with the screen's physical size (about 1.6 px per
  touch px on a 1080 px screen).
- Version 9.9-Rust, versionCode 15.

## v9.8-rust - 2026-12-22

Button press animation rework.

### Changed
- Pressed 3D buttons sink with ease-out-cubic (90 ms) and pop back with
  ease-out-back (150 ms) and a small bounce.
- A soft glow ring around the pressed button and a thin top highlight make the
  press state clearer.
- The face now darkens a little when pressed (was 5 %, now 10 %).
- Version 9.8-Rust, versionCode 14.

### Fixed
- `draw_press` no longer copies the pixel row above the button over the strip
  the face uncovers. The button body is drawn as a rounded edge-coloured shape
  instead, so cards, gradients and borders behind buttons stay clean, and no
  buffer is allocated per frame.

## v9.7-rust - 2026-12-22

Quick connect, crash log sharing, turbo buttons, mouse upgrades and profiles.

### Added
- Paired PCs list in the side menu: `HidBridge.bondedDevices()` lists bonded
  devices and `HidBridge.connectAddress()` connects to the one you tap.
- SEND LOG button on the crash card: `HidBridge.shareCrashLog()` opens Android's
  share sheet with `last_crash.txt` and `crash_java.txt`.
- Turbo (auto-fire) for A/B/X/Y with a speed slider (2-20 Hz).
- Mouse: middle-click button, scroll speed slider (20-300 %) and invert scroll.
- Five saved profile slots (was three). Tap a name to rename it with a small
  Android dialog; Del deletes the slot files.
- Update card shows the GitHub release notes and has an
  "Auto update in background" switch (downloads and opens the installer when a
  new version is found).
- Changing the button style now re-registers the HID app, so the PC shows the
  new product identity without restarting the app.

### Changed
- `minSdkVersion` stays 28 (Android 9).
- Version 9.7-Rust, versionCode 13.

## v9.6-rust - 2026-12-22

Stability, old phones, Bluetooth recovery and text fixes.

### Added
- Crash handler: a Rust panic writes `last_crash.txt` in the app folder; an
  uncaught Java exception writes `crash_java.txt`. On the next start the app
  shows a short "Recovered from a crash" card with an OK button and logs
  where the file is, then removes the note.
- Android 9 (API 28) support: minSdk 29 -> 28; legacy storage path saves the
  update APK to Downloads on Android 9; `WRITE_EXTERNAL_STORAGE` added with
  `maxSdkVersion="28"`.

### Changed
- Bluetooth link: adapter on/off broadcast is handled (re-registers on
  Bluetooth on, state off on Bluetooth off); reconnect keeps retrying every
  5 s after many failures instead of stopping; the sender thread reuses its
  output buffers (no allocation per report); refresh retries a connection
  when the app resumes while registered but not connected.
- Performance: UI frame pacing 8 ms -> 16 ms (about 60 fps) so old phones
  use less CPU and battery; removed a log line that fired on every slider
  step.
- UI: About shows the full developer name (Mouhamed Dhia Chemkhi), saved
  profile labels are cut with "..." when too long, version 9.6-Rust.
- Language fixes: Chinese entries for the Bluetooth permission, help card
  and update rows moved into the real table in `i18n.rs`; removed the unused
  Chinese lookup in `ui.rs`; added Spanish/French/German/Portuguese/Russian/
  Turkish rows for FPS, Turbo and the new crash strings.

### Notes
- Version is 9.6-Rust (versionCode 12).

## v9.5-rust - 2026-12-22

Mouse mode, per-button layout and device profiles.

### Added
- **Mouse mode**: the phone also works as a standard Bluetooth HID mouse.
  Turn it on from the side menu (**Mouse mode**) or Settings -> Feel. One
  finger drag moves the cursor, tap = left click, two-finger drag = scroll,
  two-finger tap = right click, bottom buttons hold left / right click,
  speed slider 40-200 %. The HID bridge re-registers with a mouse
  descriptor and subclass; no app or driver on the PC.
- **Edit layout** (Settings -> Pad): drag a control on the pad to move it,
  select it and use - / + to resize it on its own; Reset layout. Offsets
  and sizes are saved per control in the cfg file.
- **Device profiles**: a saved profile slot (Settings -> System) remembers
  the connected PC and loads that slot by itself when the same PC connects
  again. The menu shows how many slots are bound.
- 9-language text and Chinese entries for all new labels.

### Changed
- Version is now 9.5-Rust (versionCode 11).
- HID sender queue carries variable-length reports (7 bytes gamepad,
  4 bytes mouse).

## v9.4-rust - 2026-12-21

Bluetooth link and help update.

### Added
- Side menu button **PC has no Bluetooth?** opens a help card: use a USB
  Bluetooth dongle (Windows has its driver built in), then pair Controlatron
  from Windows Bluetooth settings. Text in all 9 languages, RTL-aware, closes
  with GOT IT, outside tap or Back.

### Changed
- Faster Bluetooth reconnect: shorter delays after a failed register, a
  dropped link and a wrong saved PC (reconnect 0.5 s, register retry 0.8 s,
  connect check 3.5 s).
- Version is now 9.4-Rust (versionCode 10).

### Notes
- Without root and without any program on the PC, Bluetooth HID is the only
  transport Windows accepts natively. USB cable and Wi-Fi need root (USB HID
  gadget) or a receiver program on the PC, so they are not included.

## v9.3-rust - 2026-12-21

Button feel, tabs, rows and Bluetooth permission polish.

### Added
- Pressed animation for every 3D button in the menu and settings: the face
  sinks into its lip while your finger is on it and pops back on release.
- Inactive settings tabs now have a lighter 3D face, so all four tabs look
  pressable.
- Menu and settings rows (theme, style, language, switches) are raised 3D
  tiles with the same pressed animation.
- **Allow Bluetooth permission** button in the side menu when Android
  blocks the Nearby devices permission. After two denials it opens the app
  settings page so the permission can be turned on.

### Changed
- 3D pad buttons (Settings -> Look) look sharper: rounded-square D-pad
  keys, pill shoulders, smaller system keys, a light face rim and a soft
  shadow. The option is still marked experimental.
- **New signing key.** v9.3 is signed with a new key. Users on v9.2 or
  older must uninstall the old app once, then install the new APK.
- Updater handles a signing key change: when the downloaded APK has a
  different key, it is saved to Downloads and the app shows a **Tap to
  remove old app** row that opens Android's uninstall dialog. Install the
  saved APK from Downloads after the removal.
- Version is now 9.3-Rust (versionCode 9).

## v9.2-rust - 2026-12-20

UI and readability release.

### Added
- 3D raised pad button option in Settings -> Look, marked experimental.
- New built-in icon set for settings rows and back/close buttons.

### Changed
- Themes reduced to 5: Midnight, Ocean, Sakura, Forest, Daylight. Accent
  colour picker and custom hue removed.
- UI buttons now use a 3D pressed-lip style; pad buttons stay flat unless the
  experimental 3D option is on.
- Settings simplified to Pad, Look, Feel and System. Empty and fake rows
  removed, every control works.
- Fonts: bundled Roboto for Latin UI text, improved Arabic/Chinese coverage.
- Version is now 9.2-Rust (versionCode 8).

### Fixed
- Side menu now closes with the X button, outside tap and Back.
- No ghost text or leftover pixels after the splash screen, menu or settings
  close.

## v9.1-rust - 2026-12-20

In-app updates from GitHub Releases.

### Added
- Quiet GitHub update check on each app start plus a
  **Check for updates** row in Settings → System; it never opens a pop-up
  by itself.
- **Update** section in Settings → System: shows the new version and APK
  type when an update is available, download progress, installing state,
  and a retry option on failure.
- Update install: the app detects the installed APK type (universal,
  arm64-only or armv7-only), downloads the same type for the new release,
  hands it to Android's `PackageInstaller`, and reopens after the update.
- Permission rows in Settings → System when Android needs them: "Allow app
  installs" and "Allow display over other apps" (the second lets Android
  15+ reopen the app after the update; the app draws no overlay).
- 9-language text for the update screens, including Arabic RTL and Chinese.
- Manifest: `INTERNET`, `REQUEST_INSTALL_PACKAGES` and
  `SYSTEM_ALERT_WINDOW` permissions and the invisible `UpdateActivity` that
  receives the installer result and reopens the app (background broadcast
  starts are blocked on Android 10+).

### Changed
- `app/build.ps1` compiles every Java file under `app/android` (HID bridge,
  update bridge, update receiver).
- App version is now `9.1-Rust` (versionCode 7).

## v9.0-rust - 2026-12-20

The Rust rewrite of Controlatron, replacing the Java v8.1 app.

### Added
- Full native UI drawn in Rust (`tiny-skia`) with Arabic, Chinese, Cyrillic,
  Latin and Turkish text shaping (`rustybuzz` + `fontdue`).
- 9 languages: العربية, English, 中文, Español, Français, Deutsch, Português,
  Русский, Türkçe, with right-to-left layout for Arabic.
- 14 gradient themes plus 16 accent colour presets and a custom hue picker.
- 8 game presets: Default, FPS, Racing, Casual, Fighting, Retro, MOBA,
  Platformer.
- 3 button styles (Nintendo, Xbox, PlayStation) and matching stick styles,
  optional 3D button caps.
- Full feel control: deadzone, 4 response curves, stick mode (mobile/fixed),
  stick travel, knob travel, invert X/Y, A/B and X/Y swap, L/R and ZL/ZR swap,
  stick swap, haptic strength/length, report rate 125/250/500 Hz.
- Bluetooth HID gamepad bridge (report ID 1, rumble output, feature report 3),
  automatic reconnect and PC rumble to phone vibration.
- Settings screen: language, themes, sizes, presets, vibration test, startup
  options and About (developer, publisher, version, engine).
- Three APKs per release: universal, arm64-only and armv7-only.

### Changed
- Cleaner, faster pad rendering: cached static layer, dirty-rect redraws and
  8 ms frame pacing.
- Repository reorganized: `app/` (Rust app), `docs/`, `res/`, `assets/`,
  `tools/`.
- New licensing: Controlatron Source-Available License (owner: Mouhamed Dhia
  Chemkhi / Xoventic). Use the source for personal use; no selling and no use
  in projects not created by the owner.
- Arabic splash font replaced with Aref Ruqaa Bold (SIL OFL 1.1).

### Removed
- Personal-use fonts and build artefacts.

## v8.1 - Java edition (not published)

Last Java version. It is kept private on the owner's machine and is not part
of this repository. See `docs/release-notes/` for older version notes
(v4.1 to v8.1).
