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
