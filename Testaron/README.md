# Testaron

A native Windows test bench for the Controlatron phone gamepad. It was
previously called ControlaTest and lived in `archive/windows/`.

- No crates. Win32 `user32`/`gdi32` for the window and drawing, `hid` +
  `setupapi` for the raw Bluetooth HID report, and `SDL3.dll` loaded at run
  time for the gamepad the game sees.
- Dark, card-based layout: pad list on the left, the selected pad (both
  sticks and the 16 buttons) in the middle, raw HID hex under it, live log at
  the bottom.

## Build

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File Testaron\build.ps1
```

Output: `Testaron\Testaron.exe` with `Testaron\icon.ico` embedded.

The script finds a mingw-w64 `gcc.exe` (WinLibs, or the LLVM bundle used by
the Android build) and builds with `cargo +stable-x86_64-pc-windows-gnu`.

## Icon

`Testaron_icon.png` is the source art. `tools/make-icons.py` builds
`Testaron\icon.ico` from it.

## Run

Put `Testaron.exe` next to the game (where `SDL3.dll` lives), or set
`MKW_DIR` to the game folder. Without SDL3 the app still shows the raw HID
report.

Keys: **F1** reset statistics, **F2** save the log, **F5** rescan raw HID.

## Note

The tool only reads. It never sends input to the phone or to Windows.
