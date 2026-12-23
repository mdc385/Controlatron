# Worklog

Every AI agent that changes this repository writes its edits here. One entry per
intentional change — not per command, not per file when several files changed
for one reason.

The log is the answer to *"who changed this, when, and what exactly did they
do?"*. It is not a changelog for players and not a replacement for `git log`:
it records the reasoning and the verification that a diff cannot show.

---

## How to add an entry

1. **Take the next number.** `E-001`, `E-002`, … Numbers are never reused and
   never renumbered, even if an edit is later reverted.
2. **Put the three identifiers first**, before the detail, in this exact shape:

   ```
   ### E-0nn — YYYY-MM-DD — <agent name> (<provider>/<model>)
   ```

3. **Fill every field below.** "What changed" must name the file and say what
   the code now does — not "fixed bug". Quote the identifier or the SQL that
   changed. Somebody reading only this file must be able to find the change.
4. **Put the entry in date order**, oldest first inside its date heading.
   New dates go at the bottom of the file.
5. **Do not delete an entry.** If a later edit undoes or replaces it, write
   `Superseded by E-0nn` in the older entry and record why in the newer one.
6. **Do not log work you did not do.** If you found a change in the working
   tree that you did not make, leave it alone and list it under
   [Not logged by an agent in this file](#not-logged-by-an-agent-in-this-file).
7. **Never paste secrets** — no DB password, no `service_role` key, no tokens.
   Reference them by name only (`PROJECT.md` §1.2).

### Fields every entry carries

| Field | What goes in it |
|---|---|
| **Edit** | `E-0nn` — the number, also in the heading |
| **Date** | `YYYY-MM-DD` (local date the edit was made) |
| **Agent** | Agent name and the model id that did it |
| **Type** | `db-migration` · `db-remote` · `app-code` · `test` · `docs` · `tooling` |
| **Files** | Every file touched, with the symbol / line region |
| **What changed exactly** | The concrete change, written so it can be reviewed without the diff |
| **Why** | The problem it solves, including the failure it prevents |
| **Verification** | The command run and its outcome — "looks fine" is not verification |
| **Status** | `working tree` · `applied to remote` · `committed <sha>` |

---

## Not logged by an agent in this file

Changes made before this file existed (v9.0-rust to v9.2-rust, commits
`449d890`, `4cd49df`, `2109bf1`) were not written by an agent that could log
them here. They are recorded only in `git log` and `CHANGELOG.md`.

---

## 2026-12-21

### E-001 — 2026-12-21 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-001 |
| **Date** | 2026-12-21 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/ui.rs` (press animation: `PressAnim`, `draw_press`, `BtnFace`, `collect_btns`, `collect_hit_btns`; `nav_row`, `toggle_row` 3D tiles; `build_menu` "Allow Bluetooth permission" button), `app/controlatron/src/pad.rs` (`draw_glyph_3d` sharper 3D pad buttons), `app/android/com/mouha/switchpad/rust/HidBridge.java` (`requestPermission`, `openAppSettings`), `app/controlatron/src/hid.rs` (`request_perm`, `m_request_perm`), `app/controlatron/src/lib.rs` (`applied.permission` → `h.request_perm()`), `app/controlatron/src/i18n.rs` (new strings), `app/AndroidManifest.xml` (`versionCode` 9, `versionName` 9.3-Rust), docs |
| **What changed exactly** | Every 3D button in the menu and settings has a pressed-down animation: the face sinks into its lip by `depth` while the finger is on it and pops back on release. Inactive settings tabs get a lighter 3D face. `nav_row` and `toggle_row` became raised 3D tiles. `draw_glyph_3d` draws rounded-square D-pad keys, pill shoulders, smaller system keys, a rim and a soft shadow. Menu shows "Allow Bluetooth permission" when `conn_state == ST_PERMISSION`; `HidBridge.requestPermission()` asks again and falls back to `ACTION_APPLICATION_DETAILS_SETTINGS` after two denials. |
| **Why** | Menu buttons did not react to touch, and Android 12+ "Nearby devices" permission could be blocked forever with no way to grant it from the app. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0 and signed APKs in `release/`. Not tested on a device (owner tests on his phone). |
| **Status** | `committed 6409965` (history rewritten 2026-12-22 to drop the co-author line) |

### E-002 — 2026-12-21 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-002 |
| **Date** | 2026-12-21 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `switchpad.keystore` (new signing key, not committed), `app/android/com/mouha/switchpad/rust/UpdateBridge.java` (`sameSignature`, `GET_SIGNING_CERTIFICATES`, MediaStore Downloads save, `uninstallOld`, `ST_NEED_UNINSTALL = 9`), `app/android/com/mouha/switchpad/rust/UpdateActivity.java` (`onInstallFailed`), `app/controlatron/src/update.rs` (`ST_NEED_UNINSTALL`), `app/controlatron/src/ui.rs` (update rows and hints), `app/controlatron/src/i18n.rs`, `app/AndroidManifest.xml`, docs |
| **What changed exactly** | The updater compares the downloaded APK signer with the installed app signer. When the keys differ it saves the APK to public Downloads and sets state `ST_NEED_UNINSTALL`; the System tab shows "Update needs a fresh install" / "Tap to remove old app", which calls `uninstallOld()` and opens Android's `ACTION_UNINSTALL_PACKAGE` dialog. |
| **Why** | The old signing key was lost, so v9.3+ uses a new key. Without this flow Android refuses the update with a signature error and the user is stuck. |
| **Verification** | `cargo check` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging` shows the new build. Not tested on a device. |
| **Status** | `committed 3fdc968` (history rewritten 2026-12-22 to drop the co-author line) |

### E-003 — 2026-12-21 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-003 |
| **Date** | 2026-12-21 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/ui.rs` (`Action::OpenHelp` / `CloseHelp`, `Ui.help`, `open_help`, `draw_help`, `is_open`, `full_cover`, `handle_back`, `on_touch`, version string), `app/controlatron/src/i18n.rs` (help text, 9 languages), `app/android/com/mouha/switchpad/rust/HidBridge.java` (reconnect delays 300/800/500/3500 ms), `app/AndroidManifest.xml` (`versionCode` 10, `versionName` 9.4-Rust), `app/build.ps1`, `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md` |
| **What changed exactly** | Side menu button "PC has no Bluetooth?" opens a full-screen help card that tells the user to use a USB Bluetooth dongle (Windows has the driver built in) and pair from Windows settings. It closes with GOT IT, an outside tap or Back. Bluetooth reconnect waits became shorter: re-register 300 ms + 800 ms retry, reconnect 500 ms, connect check 3500 ms. |
| **Why** | Without root and without any program on the PC, Bluetooth HID is the only transport Windows accepts natively. Users with a PC without Bluetooth needed a path that needs no software. |
| **Verification** | `cargo check` exit 0; `app/build.ps1` exit 0; 3 signed APKs; GitHub release `v9.4-rust` with 3 assets uploaded. Not tested on a device. |
| **Status** | `committed a073a07` (history rewritten 2026-12-22 to drop the co-author line) |

## 2026-12-22

### E-004 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-004 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/mouse.rs` (new: `Mouse`, `Layout`, `touch`, `drain_reports`, `draw`), `app/android/com/mouha/switchpad/rust/HidBridge.java` (`MOUSE_DESCRIPTOR`, `hidMode`, `setMode`, variable-length send queue `MAX_REPORT = 8`, `eventLen`, `pendingLen`, `SUBCLASS1_MOUSE` registration), `app/controlatron/src/hid.rs` (`m_set_mode`, `set_mode`, `send_mouse`, `send_bytes`, 8-byte `send_arr`), `app/controlatron/src/config.rs` (`mouse_mode`, `mouse_sens_pct`, `layout: [[i16; 3]; 20]`, cfg keys `mouse_mode`, `mouse_sens_pct`, `l1`..`l20`), `app/controlatron/src/geom.rs` (`Geometry::new` applies per-control offset/size before clamping), `app/controlatron/src/ui.rs` (`ToggleMouse`, `OpenLayout`, `LayoutDone`, `LayoutReset`, `LayoutSize`, `SliderField::MouseSpeed`, `Screen::Layout`, `draw_layout`, layout touch drag, menu "Mouse mode" and "Device profiles" rows, Pad tab "Edit layout", Feel tab "Mouse" section, profile device labels), `app/controlatron/src/lib.rs` (`mod mouse`, mouse touch/draw/report branches, `set_mode` on cfg change and startup, `load_devices`, profile `.dev` file save, auto-load slot on PC connect), `app/controlatron/src/i18n.rs` and `ui.rs` (`zh_text`) new strings, `app/AndroidManifest.xml` (`versionCode` 11, `versionName` 9.5-Rust), `app/build.ps1`, docs |
| **What changed exactly** | **Mouse mode**: `Mouse` turns touches into Bluetooth HID mouse reports `[buttons, dx, dy, wheel]`: one-finger drag moves, tap = left click, two-finger drag = wheel, two-finger tap = right click, bottom LEFT / RIGHT CLICK buttons hold, speed slider 40-200 %. `HidBridge.setMode(1)` re-registers the app with `MOUSE_DESCRIPTOR` and `SUBCLASS1_MOUSE`; `setMode(0)` restores the gamepad descriptor. **Edit layout**: `Screen::Layout` draws rings over `Geometry` controls; dragging changes `cfg.layout[id-1][0..2]` (per mille of mm), `LayoutSize(±5)` changes `cfg.layout[id-1][2]` (50-200 %), saved as `l<id>=dx,dy,size`. **Device profiles**: saving slot N also writes `profileN.dev` with the connected `h.host`; on connect the first matching slot is loaded with `copy_tuning_from`. |
| **Why** | Owner asked for more features: phone as Bluetooth mouse, per-button position/size editing, and separate settings per connected PC. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging` shows `versionCode='11' versionName='9.5-Rust'`; GitHub release `v9.5-rust` with 3 assets uploaded. Not tested on a device (owner tests). |
| **Status** | `committed 7d9e610` (history rewritten 2026-12-22 to drop the co-author line) |

### E-005 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-005 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `docs` |
| **Files** | `WORKLOG.md` (new file) |
| **What changed exactly** | Added this worklog with the entry rules, and recorded E-001 to E-004. Also stripped the AI generator and co-author trailer lines from the commit messages of v9.3, v9.4 and v9.5 and force-pushed `master` and tags `v9.3-rust`, `v9.4-rust`, `v9.5-rust` at the owner's request, so every commit shows only `mdc385`. |
| **Why** | Owner wants one place that records who changed the code and why, and wants commits under his name only. |
| **Verification** | `git log --all --format='%B' \| grep -c Freebuff` returns 0 after cleanup; `gh api repos/mdc385/Controlatron/commits/HEAD --jq .author.login` shows `mdc385`. |
| **Status** | `committed` (this entry's commit; see `git log -- WORKLOG.md`) |

### E-006 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-006 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `Testaron/` (new tracked folder moved out of ignored `archive/windows/ControlaTest/`: `Cargo.toml` package `testaron`, bin `Testaron`; `Cargo.lock`; `build.ps1`; `src/main.rs`; `README.md`; `Testaron_icon.png`; `icon.ico`), deleted `archive/windows/ControlaTest/`, `tools/make-icons.py` (rewritten), `tools/make_ui_assets.py` (comment), `assets/app_icon.png` (new source), deleted `assets/app_icon.jpg`, `assets/app_icon_master.png`, `res/drawable-nodpi/app_icon.png`, `res/drawable-nodpi/ic_launcher_fg.png`, `res/drawable/ic_launcher_bg.xml`, `res/mipmap-*/ic_launcher.png`, `res/mipmap-*/ic_launcher_round.png` |
| **What changed exactly** | Moved `ControlaTest` out of the private, git-ignored `archive/windows/` folder to the tracked root folder `Testaron/`, dropped the build output (`target/`, old `.exe`) and renamed all identifiers: package and binary `ControlaTest` -> `Testaron`, window class and title `wide("Testaron")`, log file `Testaron-log-<ms>.txt`, log line `Testaron 2.0 (Rust)`, settings folder `Testaron\settings.ini`, console resource names `Testaron.res.o` / `Testaron.rc`, output `Testaron.exe`. Old `icon.ico` removed; `tools/make-icons.py` now builds `Testaron/icon.ico` from `Testaron/Testaron_icon.png`. `tools/make-icons.py` now reads `assets/app_icon.png` instead of `assets/app_icon.jpg`, extracts the adaptive foreground by the blue channel (`min(r,g,b)` mask so the orange plate is not included), and regenerates `res/drawable-nodpi/app_icon.png` (512), `ic_launcher_fg.png` (432), `assets/app_icon_master.png` (512), legacy `ic_launcher.png` / `ic_launcher_round.png` for mdpi..xxxhdpi and the adaptive background `ic_launcher_bg.xml` is now solid `#FFD04503`. `assets/app_icon.jpg` removed. |
| **Why** | Owner wants the Windows test bench outside the private archive under the name Testaron with its own new icon, and the Controlatron Android app to use the new icon from `assets/app_icon.png` instead of the old one. |
| **Verification** | `python tools/make-icons.py` exit 0 (`source (1254, 1254)`, `ok 47430 ico bytes`, `icons ok`); `app/build.ps1` exit 0, 3 signed APKs built with the new icons; previewed adaptive foreground, round launcher and `Testaron/icon.ico` images. `Testaron/build.ps1` failed before compiling because no mingw-w64 `gcc.exe` is in PATH on this machine; Testaron.exe was not rebuilt. |
| **Status** | `committed` (this entry's commit; see `git log -- WORKLOG.md`) |

### E-007 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-007 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/lib.rs` (`CRASH_PATH`, `take_crash_note`, panic hook writing `last_crash.txt`, loop timeout 8 -> 16 ms, removed `config changed` log), `app/controlatron/src/ui.rs` (`Ui.crash`, `show_crash`, `draw_card`, `draw_help` now calls `draw_card`, `Action::CloseHelp` clears crash, `handle_back`, `on_touch`, `fit_label` for profile names, version 9.6-Rust, developer name), `app/controlatron/src/i18n.rs` (zh entries for Bluetooth permission/help/update rows, FPS/Turbo rows, crash card text in 9 languages), `app/android/com/mouha/switchpad/rust/HidBridge.java` (`installCrashLogger`, `BluetoothAdapter.ACTION_STATE_CHANGED` receiver handling, `autoConnect()` returns boolean, `reconnectRunnable` retries, connect watchdog slow retry every 5 s, `refresh()` reconnects, reuse `out7`/`out4` report buffers), `app/android/com/mouha/switchpad/rust/UpdateBridge.java` (Android 9 legacy Downloads save in `prepareNewKeyInstall`), `app/AndroidManifest.xml` (`minSdkVersion` 28, `WRITE_EXTERNAL_STORAGE` maxSdkVersion 28, `versionCode` 12, `versionName` 9.6-Rust), `app/build.ps1` (v9.6, `--min-sdk-version 28`), `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md` |
| **What changed exactly** | Panic hook writes location and message to `files/last_crash.txt`; `HidBridge.init` installs a Java uncaught exception handler writing `files/crash_java.txt`; on start `take_crash_note` reads and removes both and `ui.show_crash()` shows a centered "Recovered from a crash" card with GOT IT. `HidBridge` receivers now listen for `BluetoothAdapter.ACTION_STATE_CHANGED` (STATE_ON restarts registration or reconnects, STATE_OFF clears host and sets `STATE_BT_OFF`), `autoConnect()` returns if an attempt started, `reconnectRunnable` re-posts after 1500 ms when `connect()` refuses, watchdog after 4 failures retries every 5000 ms, sender uses static `out7`/`out4` arrays, `refresh()` calls `autoConnect()` when registered but disconnected. Rust loop timeout `Duration::from_millis(8)` -> `16`. `minSdkVersion` and aapt2 `--min-sdk-version` 29 -> 28; on API < 29 `prepareNewKeyInstall` writes the APK with `Environment.getExternalStoragePublicDirectory(DIRECTORY_DOWNLOADS)`. Missing Chinese UI strings moved from the dead `zh_text` in `ui.rs` (deleted) into `i18n.rs`; `other()` rows added for FPS, Turbo and crash card strings. Profile labels pass through `fit_label` to avoid overlap. |
| **Why** | Owner asked for v9.6: more performance, support for old phones, stronger Bluetooth connection, a crash handler, GitHub update link, and UI/spacing/language/word fixes. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.6.apk` shows `versionCode='12' versionName='9.6-Rust'`, `minSdkVersion:'28'`; translation audit script reports 0 missing keys for the other six languages and Chinese. Not tested on a device. |
| **Status** | `committed` (this entry's commit; see `git log -- WORKLOG.md`) |

### E-008 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-008 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/android/com/mouha/switchpad/rust/HidBridge.java` (`bondedDevices`, `connectAddress` + `pendingAddr`, `shareCrashLog`, `promptText`/`takePrompt`, `setStyle` re-registers HID app), `app/android/com/mouha/switchpad/rust/UpdateBridge.java` (`notes` field + `notes()` from release body), `app/controlatron/src/hid.rs` (JNI wrappers `bonded`, `connect_addr`, `share_crash`, `prompt_text`, `take_prompt`), `app/controlatron/src/update.rs` (notes polled), `app/controlatron/src/config.rs` (`mouse_scroll_pct`, `mouse_invert_scroll`, `turbo_mask`, `turbo_hz`, `auto_update`, copied by device profiles), `app/controlatron/src/mouse.rs` (three buttons with middle click, scroll speed and invert), `app/controlatron/src/ui.rs` (Action variants RenameProfile/DeleteProfile/ConnectBt/ShareCrash/ToggleTurbo/ToggleMouseInvertScroll/ToggleAutoUpdate, paired-PC list in drawer, crash card SEND LOG button, mouse and turbo rows, 5 profile rows with rename/delete, auto-update toggle and release-notes hint, version 9.7-Rust), `app/controlatron/src/i18n.rs` (new strings in 9 languages and Chinese), `app/controlatron/src/lib.rs` (turbo toggle loop and timeout, paired list polling, prompt handling, profile files `profileN.name`, delete/rename/share/connect handlers, auto-update trigger, 5 slot loops), `app/AndroidManifest.xml` (versionCode 13, 9.7-Rust), `app/build.ps1` (v9.7), `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md` |
| **What changed exactly** | Drawer shows bonded Bluetooth devices; tapping one calls `connectAddress` and closes the drawer. Crash card has GOT IT and SEND LOG; SEND LOG opens Android share sheet with the two crash files. Button style change while registered disconnects, unregisters and re-registers so the PC sees the new product name. Turbo: bitmask for physical A/B/X/Y toggles those buttons on/off at `turbo_hz` (half period 500/hz ms) with a 10 ms loop timeout while held. Mouse adds a middle button (bit 4), scroll speed multiplier and invert. Profiles: 5 slots; label = custom name, else device, else "Slot N"; tapping the label opens `EditText` dialog to rename (saved in `profileN.name`, max 24 chars), Del removes `.cfg/.dev/.name`. Update card shows release notes (700 chars flattened) and a toggle that calls `install()` once per new version when available. |
| **Why** | Owner asked to implement all 8 suggested v9.7 items. New languages (item 7: Italian, Korean, Hindi) were not added: Korean and Hindi need bundled fonts that are not in the repo, and the 9-language text tables have to be extended first. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.7.apk` shows `versionCode='13' versionName='9.7-Rust'`, `minSdkVersion:'28'`. Not tested on a device. |
| **Status** | `committed` (this entry's commit) |

### E-009 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-009 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/ui.rs` (`PressAnim` easing and `overshoot`, `begin_press`/`end_press` timings, `draw_press` body), `app/AndroidManifest.xml`, `app/build.ps1`, `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md`, `WORKLOG.md` |
| **What changed exactly** | Press animation now uses ease-out-cubic for the sink (0 -> 1 over 90 ms) and ease-out-back for the release (-> 0 over 150 ms, small bounce past rest). `draw_press` draws a soft glow ring (`argb_with_alpha`, 45 % of press), the whole button body as a rounded rect in the edge colour from `r.y` to `r.y + h + depth`, the face darkened by `0.10 * v`, and a 1.4 px white highlight line near the top. Removed the row-copy code that overwrote the strip the face leaves behind and allocated a `Vec` each frame. `v <= 0.002` guard changed to `v.abs() <= 0.002` so the bounce is drawn. Version 9.8-Rust, versionCode 14. |
| **Why** | Owner asked to make the UI button pressed animation better and fix it, without breaking anything else. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0 with no new warnings; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.8.apk` shows `versionCode='14' versionName='9.8-Rust'`, `minSdkVersion:'28'`. Not tested on a device. |
| **Status** | `committed` (this entry's commit) |

### E-010 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-010 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/mouse.rs` (scroll factor and cap, two-finger move return, pad-down return, cursor sensitivity, `drain_reports` truncation and urgent flag), `app/controlatron/src/lib.rs` (`send_mouse(rep, true)`), `app/AndroidManifest.xml`, `app/build.ps1`, `app/controlatron/src/ui.rs` (version strings), `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md`, `WORKLOG.md` |
| **What changed exactly** | Wheel: `px_notch = mm * 0.07`, `sp = (1 / px_notch) * mouse_scroll_pct / 100` (negated by invert); at most 3 notches pushed per touch event and the accumulator clamped when capped. Two-finger Move returns `(false, false)` (no full redraw); pad Down returns `(false, false)`. Cursor `sens = mm * 0.0015 * mouse_sens_pct / 100`. `drain_reports` uses `trunc()` with the clamp and pushes movement with `urgent = true`; `lib.rs` calls `h.send_mouse(rep, true)` for every mouse report. Version 9.9-Rust, versionCode 15. |
| **Why** | Owner reported mouse mode broken and very laggy. Root causes: scroll factor 0.06 gave ~35 notches per swipe and flooded the queue; two-finger move redrew the full screen on every touch event; movement went through the rate-limited pending slot. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.9.apk` shows `versionCode='15' versionName='9.9-Rust'`, `minSdkVersion:'28'`. Not tested on a device. |
| **Status** | `committed` (this entry's commit) |

### E-011 — 2026-12-22 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-011 |
| **Date** | 2026-12-22 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `assets` |
| **Files** | `tools/make-icons.py`, `res/drawable/ic_launcher_bg.xml`, `res/drawable-nodpi/ic_launcher_fg.png`, `res/drawable-nodpi/app_icon.png`, `res/mipmap-*/ic_launcher*.png`, `assets/app_icon.png`, `assets/app_icon_master.png`, `app/AndroidManifest.xml` (label, roundIcon, version 9.10-Rust, versionCode 16), `app/build.ps1`, `app/controlatron/src/ui.rs` (version strings), `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md`, `WORKLOG.md` |
| **What changed exactly** | Icon art reverted to the old white gamepad glyph (`assets/icon_glyph_src.png`, cleaned mask: threshold 140, low-alpha haze removed) on the old orange gradient plate `#FF9600 -> #FF2E00`; adaptive foreground uses 190 px glyph width in the 432 px layer; legacy/round mipmaps generated from the 512 px orange plate; background drawable gradient restored. Manifest `android:label` changed from `Controlatron Rust` to `Controlatron` and `android:roundIcon` to `@mipmap/ic_launcher_round`. |
| **Why** | Owner asked to remove the current icon, put back the old orange icon and show only the name Controlatron. |
| **Verification** | `python tools/make-icons.py` exit 0; previews of legacy, adaptive round and round mipmap checked by eye; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.10.apk` shows `application-label:'Controlatron'`, `versionCode='16'`, `versionName='9.10-Rust'`, `minSdkVersion:'28'`. Not tested on a device. |
| **Status** | `committed` (this entry's commit) |

### E-012 — 2026-12-23 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-012 |
| **Date** | 2026-12-23 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `fix` |
| **Files** | `app/android/com/mouha/switchpad/rust/HidBridge.java`, `app/controlatron/src/mouse.rs`, `input.rs`, `pad.rs`, `ui.rs`, `lib.rs`, `AndroidManifest.xml` (9.11-Rust, versionCode 17), `app/build.ps1`, `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md`, `WORKLOG.md` |
| **What changed exactly** | HID descriptor now has both gamepad collection (report 1, unchanged 7-byte layout) and mouse collection (report 2, 4 bytes) so the PC never sees a different descriptor; `setMode` no longer unregisters, it clears queues, saves the host, disconnects and reconnects in the new mode; sender drops 4-byte reports in gamepad mode and 7-byte reports in mouse mode, merges waiting mouse reports (deltas and wheel summed, button changes queued in order) and limits mouse reports to 5 ms spacing. Mouse sensitivity 0.0015 -> 0.0022. Side menu quick rows (Pad, App) removed. Theme rows draw accent ring 3 dp, brighter gradient and centre dot. Input stores `press_off` per button; pad 3D buttons and UI `PressAnim` tilt toward the finger. Layout editor draws a 5 % grid and snaps dragged control centres to it, offsets clamp +/-1000. |
| **Why** | Owner reported: cursor moves by itself on the PC in controller mode, mouse lag, requested disconnect/reconnect when switching to mouse and back, simpler side menu, visible theme colours, realistic 3D press, aligned layout editor. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.11.apk` shows `versionCode='17' versionName='9.11-Rust' application-label:'Controlatron' minSdkVersion:'28'`. Not tested on a device or a PC. |
| **Status** | `committed` (this entry's commit) |

### E-013 — 2026-12-23 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-013 |
| **Date** | 2026-12-23 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `app-code` |
| **Files** | `app/controlatron/src/config.rs`, `app/controlatron/src/ui.rs`, `app/controlatron/src/lib.rs`, `app/controlatron/src/i18n.rs`, `app/android/com/mouha/switchpad/rust/HidBridge.java`, `app/android/com/mouha/switchpad/rust/UpdateBridge.java`, `app/AndroidManifest.xml`, `app/build.ps1`, `CHANGELOG.md`, `README.md`, `README.ar.md`, `SECURITY.md`, `WORKLOG.md` |
| **What changed exactly** | Removed background auto update (`auto_update` field, ToggleAutoUpdate action, toggle row, lib.rs auto-download trigger). UpdateBridge download uses 128 KB buffers, BufferedInputStream, no HTTP cache, `Accept-Encoding: identity`, MAX_PRIORITY thread, 128 KB APK copy buffer. Update row has `Lead` marks: yellow `!` badge for UPD_AVAILABLE, live accent spinner ring (`draw_spinner`) for CHECKING/DOWNLOADING/INSTALLING, download icon otherwise; menu Settings button shows the yellow `!` badge; menu cache key includes update state. Added `IconKind` vector icons (`draw_icon`) on settings tabs, menu buttons, update row, Test vibration button. Layout row `nav_row` takes `lead`. Config adds `idle_snooze` (default true) and `idle_minutes` (default 5, 1-60), UI toggle/slider in System > Startup and `Action::ToggleIdleSnooze`; lib.rs tracks `last_activity`, enters snooze after the chosen minutes with no touch/held control, sends a neutral 7-byte report, stops input reports, dims with `Ui::draw_snooze` ("Snooze - tap to wake"), wakes on touch, timeout 900 ms while snoozed. Security: manifest `usesCleartextTraffic=false`; UpdateBridge `allowedUrl` (HTTPS only: github.com, api.github.com, *.githubusercontent.com, checked before and after redirects); `checkApk` requires package name `com.mouha.switchpad.rust` and valid signer, wrong package deleted, different signer still goes to Downloads/uninstall flow; HidBridge accepts only bonded devices (`onConnectionStateChanged`, `connectAddress` regex + bond check), caps onGetReport buffer to 64 bytes, clears send queues on disconnect/autoConnectEnabled, faster reconnect timings (250 ms reconnect, 1 s retry, 6 ms re-register delay) and watchdogs 2.5 s. Vibration: shared `vibrate()` uses VibrationAttributes.USAGE_TOUCH on API 30+, DEFAULT_AMPLITUDE when no amplitude control, minimum 8 ms, falls back to `performHapticFeedback(VIRTUAL_KEY, FLAG_IGNORE_GLOBAL_SETTING)`; PC rumble uses it. i18n adds `min_suffix` and new strings. Manual Lighthouse notes (Ar/En); 9.12-Rust strings and versionCode 18. |
| **Why** | Owner asked to remove background auto update, make in-app download faster, show yellow `!` and theme-colour loading ring, add icon and animation touches, improve security with Windows/connection checks, add idle snooze with custom time, strengthen Bluetooth, and fix vibration. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `app/build.ps1` exit 0; `aapt2 dump badging release/Controlatron-Rust-v9.12.apk` shows `versionCode='18' versionName='9.12-Rust' application-label:'Controlatron' minSdkVersion:'28'`. Not tested on a phone or a PC. |
| **Status** | `committed` (this entry's commit) |


### E-014 — 2026-12-23 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-014 |
| **Date** | 2026-12-23 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `docs` |
| **Files** | `README.md`, `README.ar.md`, `docs/ARCHITECTURE.md`, `WORKLOG.md` |
| **What changed exactly** | Rewrote both READMEs with the same 7 screenshot files and unchanged image paths, adding a contents list, updated badges (Android 9+, no root, no PC app), quick start, accurate mouse mode text (Settings > Feel, middle click, scroll speed), idle snooze, update badge/spinner/security, FAQ and troubleshooting, expanded privacy/security, updated architecture and repository layout, an ideas section, and a link to CHANGELOG for older releases. Updated `docs/ARCHITECTURE.md` to v9.12: composite gamepad+mouse HID descriptor, mouse.rs/update.rs rows, bonded-only reconnect and 16 ms frame pacing. No app code changed. GitHub repo description and topics were updated through `gh repo edit`. |
| **Why** | Owner asked to make the GitHub page and README texts better without changing the screenshots. |
| **Verification** | Checked that both READMEs reference the same 7 screenshot files (`pad`, `menu`, `themes`, `feel`, `languages`, `system`, `update`); no image files changed. `git diff --stat` shows only the three doc files; pushed to `master`. No app build needed (docs only). |
| **Status** | `committed` (this entry's commit) |

### E-015 — 2026-12-23 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-015 |
| **Date** | 2026-12-23 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `feature` |
| **Files** | `app/controlatron/src/config.rs`, `i18n.rs`, `i18n_extra.rs` (new), `ui.rs`, `lib.rs`, `hid.rs`, `app/android/com/mouha/switchpad/rust/HidBridge.java`, `app/AndroidManifest.xml`, `app/build.ps1`, `CHANGELOG.md`, `README.md`, `README.ar.md`, `docs/ARCHITECTURE.md`, `WORKLOG.md` |
| **What changed exactly** | Themes: `THEME_COUNT` 5 → 8 with Sunset (`0xFF1C1008` bg, `0xFFFF9F43` accent), Grape (`0xFF140B24` bg, `0xFFB388FF` accent) and Carbon (`0xFF000000` bg, `0xFF0D0D0D` panel, `0xFFE6E9F0` accent); names added in AR/ZH/ES/FR/DE/PT/RU/TR/IT/NL; `theme_names()` now returns `&[&str; THEME_COUNT]`. Languages: `LANG_COUNT` 9 → 11, `LANG_NAMES` adds Italiano and Nederlands; new `i18n_extra.rs` `lookup(lang, en)` with 186 Italian/Dutch rows (all 183 table keys plus the 3 split mouse-hint keys); `i18n::tr` falls back to `i18n_extra::lookup` for langs 9/10; tutorial pages added for IT/NL and counts updated to 8 themes / 11 languages everywhere; `toast_saved/loaded/empty` arms added. Diagnostics: `Settings → System → Diagnostics` card (Link, PC, Link time, Latency, Mode, Report rate, Reports sent, Send failures, Reconnects) plus `Share diagnostics` (`Action::ShareDiag` → `Applied.share_diag` → `diag_report()` in `lib.rs` → `HidBridge.shareText`) and `Reset counters` (`Action::ResetStats`); `Ui::set_connection` takes latency, link seconds and reconnects, `ContentKey`/`B`/`build_settings_cache` carry them; `hid.rs` adds `reconnects`, `connected_since`, `connected_secs()`, `share_text()` and JNI lookups for `reconnects()`/`shareText`; `HidBridge.java` adds `reconnects` counter (incremented on `STATE_DISCONNECTED` and `onVirtualCableUnplug` before reconnect), `reconnects()`, `resetStats()` zeroes it, and `shareText(subject, text)`. Snooze screen-off: keep-screen-on is now effective `cfg.keep_screen_on && !snoozed` in `lib.rs` (`want_keep` set when snooze starts, wakes or is turned off; cfg change and resume recompute it); second hint in Settings → System. Version 9.13-Rust, versionCode 19; README/README.ar/ARCHITECTURE/CHANGELOG updated (same 7 screenshots, unchanged); release v9.13-rust with 3 APKs. |
| **Why** | Owner asked to implement items 6, 5, 4 and 3 from the suggestions list: more themes, snooze auto screen-off, Italian/Dutch languages, and connection diagnostics. |
| **Verification** | `cargo check --manifest-path app/controlatron/Cargo.toml --target aarch64-linux-android` exit 0 (no new warnings); `app/build.ps1` exit 0, three APKs built in `release/`; `aapt2 dump badging` shows `versionCode='19' versionName='9.13-Rust'`, minSdk 28; script check confirms all 182 i18n keys exist in Italian/Dutch. Not tested on a phone or a PC. |
| **Status** | `committed` (this entry's commit) |

### E-016 — 2026-12-23 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-016 |
| **Date** | 2026-12-23 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `refactor` |
| **Files** | `R-Controlatron/*` (moved from `app/`), `Controlatron/*` (new folder from `archive/android-java-v8.1`), `.gitignore`, `README.md`, `README.ar.md`, `CHANGELOG.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`, `WORKLOG.md` |
| **What changed exactly** | Moved the Rust app with `git mv app R-Controlatron` (same depth, so `include_bytes!("../../../res/...")` and shared root `res/`/`assets/` keep working). Renamed the Rust app to R-Controlatron: manifest `android:label` and version 9.14-Rust / versionCode 20; splash wordmark, settings breadcrumb, menu footer, About row, diagnostics header and share subject; build.ps1 `$VERSION='9.14'` and APK names `R-Controlatron-v9.14[-arm64|-armv7].apk`; UpdateBridge reads `/releases?per_page=20` and picks the newest non-draft release whose tag ends with `-rust`, and the new-key file name is `R-Controlatron-<tag>.apk`. Bluetooth device name `Controlatron` kept. Created `Controlatron/` from the old Java v8.1 archive: `AndroidManifest.xml`, `src/com/mouha/switchpad/{MainActivity,NativeCore,SplashView,Strings}.java`, new pure-Java `build.ps1` (no Rust core, no gcc; `Controlatron-v8.1.apk`), `tools/ApkPacker.java`, `README.md`. `.gitignore` updated for the new build paths. README/README.ar/ARCHITECTURE/DEVELOPMENT/CHANGELOG updated for the two-app layout and update channel. Not done: bringing the Java Controlatron app to feature parity with R-Controlatron v9.14 (it still has the v8.1 UI, 5 themes, 2 languages, no mouse/snooze/update/diagnostics/presets/turbo). Not published a Java release yet. |
| **Why** | Owner asked to rename the Rust app to R-Controlatron, have two top-level folders `Controlatron` (normal Android/Java app) and `R-Controlatron` (Rust app), update the old Java app to the same features, and update GitHub. |
| **Verification** | `cargo check --manifest-path R-Controlatron/controlatron/Cargo.toml --target aarch64-linux-android` exit 0; `R-Controlatron/build.ps1` exit 0, three APKs built; `aapt2 dump badging release/R-Controlatron-v9.14.apk` shows `versionCode='20' versionName='9.14-Rust'` label `R-Controlatron`; `Controlatron/build.ps1` exit 0 (`Controlatron-v8.1.apk`, pure Java, no `lib/` entries). Java feature parity NOT done. Not tested on a phone or PC. |
| **Status** | `committed` (this entry's commit) |

### E-017 — 2026-12-23 — Buffy (Freebuff/assistant)

| Field | Value |
|---|---|
| **Edit** | E-017 |
| **Date** | 2026-12-23 |
| **Agent** | Buffy (Freebuff/assistant) |
| **Type** | `feature` |
| **Files** | `Controlatron/src/com/mouha/switchpad/MainActivity.java`, `Controlatron/src/com/mouha/switchpad/Strings.java`, `Controlatron/AndroidManifest.xml`, `Controlatron/build.ps1`, `Controlatron/README.md`, `CHANGELOG.md`, `WORKLOG.md` |
| **What changed exactly** | Java app parity stage 1. Themes: `THEME_BG/BG2/PANEL/ACCENT/NAMES` now have 8 entries with the R-Controlatron colours (added Sunset, Grape, Carbon; Carbon is AMOLED black with a silver accent). Diagnostics: new `Diagnostics` section in Settings -> System with `diagRow()` rows (link state, PC, link time, latency, mode Gamepad, report rate, reports sent, send failures, reconnects), `SHARE DIAGNOSTICS` (`shareDiagnostics()` builds a plain-text report and opens `ACTION_SEND`, subject `Controlatron diagnostics`) and `RESET COUNTERS` (`resetCounters()` zeroes sent/failed/retried/reconnects/latency/peak). Added `reconnects` counter, incremented in `scheduleReconnect()` after the pending guard. Arabic entries for all new labels in `Strings.java`; tutorial text updated to 8 themes; version strings updated to 9.14-Java. Manifest versionCode 37, versionName `9.14-Java`; `Controlatron/build.ps1` `$VERSION='9.14'` (output `Controlatron-v9.14.apk`). `Controlatron/README.md` lists what is done and what is still missing. Not done in this stage: mouse mode, in-app updater, idle snooze, turbo, swaps, menu-left, haptic sliders, 11 languages, crash recovery card, Android 9 minSdk, per-PC profile binding. No Java release published yet. |
| **Why** | Owner asked to continue bringing the normal Java app to the same features as R-Controlatron. |
| **Verification** | `Controlatron/build.ps1` exit 0 (`Controlatron-v9.14.apk` built and signed); `aapt2 dump badging` shows `versionCode='37' versionName='9.14-Java'` label `Controlatron`. Not tested on a phone or a PC. |
| **Status** | `committed` (this entry's commit) |
