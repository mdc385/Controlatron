Controlatron v5.0 - locked performance, minimal UI, Rust core
==============================================================

APK: Controlatron-Native-v5.0.apk
Version: 5.0 (versionCode 27)
Package: com.mouha.switchpad  (same key and package for clean upgrades)
Minimum: Android 9 / API 28; phone must support Bluetooth HID device role
Native core: Rust (libcontrolatron_core.so, arm64-v8a / armeabi-v7a / x86_64)

WHY v5.0
--------
The old settings let a layout/size/sound combination push a low-end phone into
seconds of touch delay. v5.0 locks the control path to the fastest safe values
and removes the options that only added latency or clutter.

PERFORMANCE (NO SETTING TO BREAK)
---------------------------------
* 500 Hz reports, 2 ms scheduler.
* Floating mobile stick, 100% range, linear response, 5% deadzone.
* 100% pad size; old oversized layouts are reset once (cfgver 5).
* Sound off, local button haptics off; no SoundPool/WAV work at startup.
* Static pad layer is RGB_565 (half the pixel bandwidth).
* Presses/sticks invalidate only their rectangle, not the whole screen.
* Drawing is capped at ~60 fps; HID is never throttled by drawing.
* Rust response LUT; no Math.pow in the touch path.
* Unbuffered touch dispatch.

MINIMAL UI
----------
* The old 1990s side drawer is gone. The menu is a full-screen dashboard:
  PLAY / PAIR, MOVE CONTROLS / SETTINGS, connection state and stats.
* Vector icons (play, link, gamepad, sliders, move, bolt), OLED-friendly
  dark surfaces, section dots and a single primary PLAY action.
* Motion: 40 ms card stagger, subtle 0.975 press scale, fade + 3.5% rise
  for panels, faster exit than enter, and reduced-motion support.
* Settings now contains only: performance status + re-apply, Theme,
  Button style, Show latency, PC rumble, Layout, Reset, Done.
* Removed from the UI: stick mode/range, response, deadzone, report rate,
  UI/stick/button size, labels, invert, sound on/volume/pack/connect,
  vibration level, profiles and the old extra rows. The stored profile data
  is left untouched on disk but is not applied.
* Edit toolbar: drag any control, RESET CONTROL, DONE (no size buttons).

WINDOWS RUMBLE / PAIRING
------------------------
* HID output report 2 -> shim Rumble callback -> phone vibration.
* PC rumble is off by default for maximum performance; enable it in Settings.
* Feature report 3 identifies the pad even after a rename.
* Pairing mode, forget host, connect watchdog, HID registration watchdog,
  reconnect backoff, virtual-cable-unplug handling.
* BLUETOOTH_ADVERTISE requested on Android 12+.

CONTROLATRON TEST (PC)
----------------------
ControlatronTest.exe replaces text.exe.
* Automatic SDL gamepad + raw Bluetooth HID detection.
* Up to 8 pads; the PADS list shows every pad live with axes, hat, button
  count, rate, gap and SYNC/DIFF.
* Raw HID rescanned every 3 seconds and with F5.
* Rust core (controlatron_test_core.dll) decodes reports; C fallback remains.
* F6 sends a rumble test to the selected raw device.
* PADS shows all controllers at once (up to 8), with SYNC/DIFF per row.
* F1 resets stats, F2 saves the log.
* Modern dark layout; 4+ controllers at once.

HID CONTRACT
------------
Report ID 1 is still 7 bytes:
LX, LY, RX, RY, hat, buttons low, buttons high.
Report IDs 2 (rumble output) and 3 (identity feature) are additive.

UPGRADE / FIRST INSTALL
-----------------------
1. Install the APK over 4.x; the same key upgrades cleanly.
2. If Windows keeps an old cached descriptor, remove the pad once and pair
   again (input report 1 is unchanged).
3. On Android 12+, allow Nearby devices.
4. Keep the phone unlocked and Controlatron in front while pairing;
   Samsung/Android may block HID registration when the app is backgrounded.

WINDOWS SHIM
------------
  windows\build-shim.ps1
  windows\install-shim.ps1 -WhatIf
  windows\install-shim.ps1

The current game install has the v3 shim and a backup of SDL3.dll/mkw.ini.
Use -Uninstall to restore the original SDL3.dll.

BUILD
-----
  .\build.ps1
Requirements: SDK platform 35, NDK 28, JDK 17, Rust GNU host toolchain.
Output: release/Controlatron-Native-v5.0.apk
