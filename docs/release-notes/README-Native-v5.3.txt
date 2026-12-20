Controlatron v5.3 - phone link, Bluetooth hardening, more controls
=================================================================

APK: Controlatron-Native-v5.3.apk
Version: 5.3 (versionCode 30)
Package: com.mouha.switchpad  (same key and package for clean upgrades)
Minimum: Android 9 / API 28; phone must support Bluetooth HID device role
Native core: Rust (libcontrolatron_core.so, arm64-v8a / armeabi-v7a / x86_64)

WHY v5.3
--------
"Does it work with a dongle?" and "can I use one phone as the pad for another
phone?" both reduce to the same thing: this app is a real Bluetooth HID
gamepad, and whatever is on the other end must be a HID host. v5.3 makes that
path visible, self-healing and explained, then adds the controls that were
still missing.

LINK TO PHONE  (menu -> LINK TO PHONE)
--------------------------------------
Android has a HID host built in, so the second phone needs no app at all:
  1. Second phone: Settings > Bluetooth > pair "Controlatron".
  2. Keep Controlatron in front while pairing.
  3. Start a game with controller support on the second phone.
The page shows live HID state, whether the host is a PC or a PHONE, the last
host, sent/fail counters, and buttons for MAKE DISCOVERABLE (5 min), OPEN
BLUETOOTH SETTINGS and DISCONNECT HOST.
Limit, stated in the app: touch-only mobile games never see a gamepad.

BLUETOOTH
---------
* Adapter on/off is handled live: turning Bluetooth back on re-registers the
  HID app and reconnects by itself instead of needing an app restart.
* A host that finishes pairing is connected immediately (bond-state listener)
  instead of waiting for the next discovery round.
* The pad only becomes discoverable when there is no bonded PC/phone to
  reconnect to, so the system "make visible" prompt stops appearing on every
  launch once the host is known.
* Connection status names the host and its class: CONNECTED to DESKTOP-XX [PC]
  or ... [PHONE].
* Settings -> Bluetooth shows adapter name/address, HID registration, current
  and last host, counters and peak latency, with RECONNECT NOW, MAKE
  DISCOVERABLE and FORGET SAVED HOST.
* Dongles: Classic (BR/EDR) + HID host works; BLE-only adapters cannot see a
  HID gamepad. Nothing changes on the phone side.

MORE CONTROLS
-------------
* Layout: Stick travel 80-120% and Deadzone 0-15% sliders (deadzone was
  hard-locked at 5%; default stays 5%, so an upgrade feels identical).
* Diagnostics: Keep screen on, so the pad does not dim mid-race.
* cfgver 8 remembers deadzone, stick travel and keep-screen-on.
