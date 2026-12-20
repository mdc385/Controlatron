Controlatron v5.1 - resizable buttons and sticks
=================================================

APK: Controlatron-Native-v5.1.apk
Version: 5.1 (versionCode 28)
Package: com.mouha.switchpad  (same key and package for clean upgrades)
Minimum: Android 9 / API 28; phone must support Bluetooth HID device role
Native core: Rust (libcontrolatron_core.so, arm64-v8a / armeabi-v7a / x86_64)

WHY v5.1
--------
v5.0 locked the pad to 100% size with no way to change it. That was fine for
the performance complaint but wrong for real hands: every thumb is different,
and a fixed layout is either too small to hit or too big for the screen.
v5.1 brings back size only - feel stays locked.

WHAT IS NEW
-----------
* MOVE CONTROLS now resizes. Tap a control, then press SIZE - / SIZE +.
  The toolbar shows the selected control and its size (e.g. "RIGHT STICK 120%").
  Range 60% - 160% in 5% steps, one control at a time.
* Settings -> Layout has two global sliders:
  - Stick size 70% - 140%
  - Button size 80% - 170%
  Both apply live while dragging, so you see the result immediately.
* Sizes are saved. Per-control sizes go to cfgver 6; the old v5 layout reset
  still runs only once, so an upgrade keeps the layout you already moved.
* RESET LAYOUT returns positions, per-control sizes and both global sliders
  to 100%.
* The edit toolbar is full width now, so its buttons can never be squeezed
  off-screen on a narrow phone.

WHAT IS STILL LOCKED (UNCHANGED FROM v5.0)
------------------------------------------
* 500 Hz reports, 2 ms scheduler, 5% deadzone, linear response.
* Floating mobile stick, 100% range.
* Sound off, local haptics off by default, PC rumble off by default.
* Static pad layer in RGB_565, dirty-rect invalidation, ~60 fps draw cap,
  unbuffered touch dispatch, Rust response LUT.
* No stick mode/range, response, deadzone, report rate, labels, invert,
  sound or profile controls in the UI.

TOUCH LATENCY
-------------
Nothing on the touch-to-report path changed in v5.1: resizing only changes
geometry at recompute time, not the per-event code. Size changes are applied
on the main thread once, then the pad view redraws from its cached layer.

HID CONTRACT
------------
Report ID 1 is still 7 bytes:
LX, LY, RX, RY, hat, buttons low, buttons high.
Report IDs 2 (rumble output) and 3 (identity feature) are additive.
No descriptor change, so Windows does not need to remove and re-pair.

UPGRADE
-------
1. Install the APK over 5.0; the same key upgrades cleanly.
2. Open MOVE CONTROLS, tap a control, use SIZE - / SIZE +, press DONE.
3. Fine tune everything at once in Settings -> Layout.

BUILD
-----
  .\build.ps1
Requirements: SDK platform 35, NDK 28, JDK 17, Rust GNU host toolchain.
Output: release/Controlatron-Native-v5.1.apk

BUTTON ART
----------
The Xbox and PlayStation button sets never showed up. It was a code bug, not
missing files: the pad keeps three sets of bitmaps and decodes the Xbox/PS ones
on first use. The "already decoded?" test checked whether the array row was
null, but `new Bitmap[3][4]` already creates three non-null rows full of nulls,
so the test passed before anything was decoded and every Xbox/PS glyph stayed
null - invisible, while Nintendo worked. A boolean `styleReady[]` flag now does
the job.

All 42 glyphs were also redrawn from scratch (`tools\make-button-assets.py`,
Pillow, 4x supersampled, 256x256):
* Nintendo: white discs with black A/B/X/Y, L/R/ZL/ZR pills, -/+, Home, Capture,
  D-pad arrows, L3/R3 stick markers.
* Xbox: coloured A(green) B(red) X(blue) Y(yellow) discs with white letters,
  LB/RB/LT/RT pills, View/Menu pills, Xbox nexus home, share.
* PlayStation: green triangle, pink square, red circle, blue cross, L1/R1/L2/R2,
  Create/Options, PS logo, camera.
The generator is kept in the repo, so the art can be re-rendered without hunting
for downloads.
