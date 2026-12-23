# Testaron

A native Windows test bench (Rust, Win32, no external crates) for the
Controlatron phone gamepad. It tests **both editions**:

| App | HID device | What Testaron reads |
| --- | --- | --- |
| Controlatron (Java) | gamepad collection, report 1 (7 bytes) | gamepad report |
| R-Controlatron (Rust) | gamepad collection + mouse collection in one descriptor | gamepad report 1 (7 bytes) and mouse report 2 (4 bytes: buttons, X, Y, wheel) |

The phone registers one of three HID product names (Nintendo Switch Pro
Controller, Xbox Wireless Controller, DualSense Wireless Controller) plus the
Bluetooth name **Controlatron**. Testaron matches all of them and recognises
the Rust app by its mouse collection; the App row shows `Controlatron (Java)`
or `R-Controlatron (Rust)`.

## Design

- The same **8 themes** as Controlatron / R-Controlatron, built from the same
  background, panel and accent colours and the same text rules: Midnight,
  Ocean, Sakura, Forest, Daylight, Sunset, Grape, Carbon (AMOLED black).
- English and Arabic, with right-to-left layout in Arabic. Settings are saved
  in `%LOCALAPPDATA%\Testaron\settings.ini`.
- Card layout: pad list on the left, the selected pad (both sticks and the 16
  buttons) in the middle, raw HID hex under it, live log at the bottom.

## Build

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File Testaron\build.ps1
```

Output: `Testaron\Testaron.exe` with `Testaron\icon.ico` embedded.

The script uses mingw-w64 `gcc.exe` (on `PATH` or in `MINGW_BIN`) with
`cargo +stable-x86_64-pc-windows-gnu` when it is found. Otherwise it uses
Visual Studio 2022 C++ tools (found automatically, or set `TESTARON_VCVARS` to
`vcvars64.bat`) with `cargo +stable-x86_64-pc-windows-msvc`.

## Run

Put `Testaron.exe` next to the game (where `SDL3.dll` lives), or set
`MKW_DIR` to the game folder. Without SDL3 the app still shows the raw HID
reports.

Keys: **1 2 3** tabs, **T** theme, **L** language, **F1** reset statistics,
**F2** save the log, **F5** rescan raw HID.

## Note

The tool only reads. It never sends input to the phone or to Windows.
