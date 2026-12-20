Controlatron v5.4 - new menu, new settings, 25 themes, photo background.

APK: Controlatron-Native-v5.4.apk
Zip: Controlatron-Native-v5.4.zip
Minimum: Android 9 / API 28.
Package and signing key are unchanged: com.mouha.switchpad.

WHAT CHANGED
- New side menu. One accent mark, a status card, play tiles, then quiet
  rows for Theme, Background picture, Layout profiles and Rename.
- New settings with three pages: Pad, Look, System.
  Pad: feel, size, move controls, reset layout, profiles.
  Look: themes, background picture, button style.
  System: Bluetooth, haptics, screen, PC/Steam, reset.
- 25 themes: 23 dark, 2 light (Paper, Daylight) and Custom.
  Tap a swatch to apply it at once.
- Custom background from the phone gallery. The picture is copied into the
  app, cropped to fill the pad, and a Dim slider keeps the controls readable.
  Remove it any time; the pad goes back to its theme glow.
- Phone-friendly type and spacing (dp based), rounded cards, larger buttons.
- Settings scroll position is kept when a row changes a value.

NOT CHANGED
- HID descriptor, report ID 1, 7-byte report, report 2 rumble,
  report 3 identity, pairing flow, sender FIFO, 500 Hz loop,
  package name and signing key.

UPGRADE
Install over v5.3. Settings, profiles and the paired host are kept.
Old theme index 10 (Custom) moves to the new Custom entry once.

BUILD
powershell -NoProfile -ExecutionPolicy Bypass -File build.ps1
Requires SDK platform 35, NDK, JDK 17, Rust GNU toolchain and MinGW-w64.
