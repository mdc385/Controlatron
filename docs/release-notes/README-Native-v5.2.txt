Controlatron v5.2 - stick modes, haptics, Steam notes
=====================================================

APK: Controlatron-Native-v5.2.apk
Version: 5.2 (versionCode 29)
Package: com.mouha.switchpad  (same key and package for clean upgrades)
Minimum: Android 9 / API 28; phone must support Bluetooth HID device role
Native core: Rust (libcontrolatron_core.so, arm64-v8a / armeabi-v7a / x86_64)

WHY v5.2
--------
v5.1 fixed size. This one fixes the two things that made the pad feel wrong:
the sticks looked and behaved like a phone gamepad with no way out, and the
phone never vibrated.

STICK MODE  (Settings -> Layout -> Stick mode)
----------------------------------------------
* Mobile - the base appears under your thumb and the knob slides inside it.
* Fixed  - the ring stays where it is and the knob travels like a real stick
  (1.35 ring radii of travel, deadzone still 5%).
The knob itself is now a filled, rim-lit thumb instead of a dot painted in the
deck colour, so you can actually see where the stick is.
Travel, deadzone and report rate are untouched: 500 Hz, linear, 5%.

HAPTICS  (Settings -> Feedback)
-------------------------------
* Touch haptics - on by default, one tick per press, on its own thread so the
  report loop never waits for the motor.
* Haptic strength - Soft / Medium / Strong (9 ms / 15 ms / 24 ms, amplitude
  85 / 160 / 235).
* PC rumble (game) - on by default; the shim/game sends HID output report 2
  and the phone vibrates with the requested strength.
* TEST VIBRATION button fires a two-pulse pattern so you can check the motor
  without launching a game.

STEAM / MK1
-----------
Nothing in the HID descriptor changed, so no re-pairing. The app now carries a
"STEAM + MK1 SETUP" page (Settings -> PC / Steam) with the exact clicks:

1. Steam -> Settings -> Controller -> enable Generic Gamepad Configuration
   Support and Xbox Configuration Support.
2. Test controller. If it does not light up, map axes/buttons once in Big
   Picture; Steam then exposes an Xbox 360 pad to games.
3. MK1 -> Properties -> Controller -> Enable Steam Input. MK1 is XInput-only,
   which is why Silksong works (it reads DirectInput directly) and MK1 did not.

Also in v5.2
------------
* cfgver 7 remembers stick mode, haptics, strength and rumble across restarts.
* RE-APPLY OPTIMAL SETTINGS no longer silences haptics.
* Menu and Settings header report v5.2.
