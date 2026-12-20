Controlatron 8.1 - build 36
Xoventic. All rights reserved.

FILES
  Controlatron-Native-v8.1.apk         universal (arm64-v8a + armeabi-v7a + x86_64)
  Controlatron-Native-v8.1-arm64.apk   ARM 64-bit phones only
  Controlatron-Native-v8.1-armv7.apk   older 32-bit phones only
  Controlatron-Native-v8.1.zip         the three APKs and this file

Install one APK. Keep the same signing key so the upgrade is clean.
Minimum Android 10 (API 29).

WHAT IS NEW IN 8.1
  - Stick art: a new "Stick style" choice. Match buttons, Nintendo, Xbox or
    PlayStation. The stick ring and cap art follow the choice.
  - Side menu: one clear list. Some status, one Pair button, then three named
    groups: Pad, Connection and App. Nothing repeats.
  - Settings: four tabs instead of three. Pad is placement and size. Look is
    colours and art. Feel is stick, vibration and sound. System is link,
    screen and app. Every group is named, and no group appears twice.
  - New icon: the gamepad is smaller on a rounded dark tile, so launchers no
    longer show a zoomed crop. Legacy and adaptive icons both updated.
  - Side menu: 3D buttons now has its own row in Customize, so it is one tap
    away without opening the settings.
  - Profiles: three ready presets (Nintendo, Xbox, PlayStation) set the button
    art, the stick art and the standard placement in one tap.
  - Profiles: numbered slots 1 to 9. Nine saved setups is the maximum.
  - Layered menu animation: the drawer now rises with a short overshoot and
    each card follows in a stagger.
  - Settings: the whole page scrolls, header included. The title no longer
    stays pinned on top.
  - Language direction: English is always left to right, Arabic is always
    right to left. The app language decides, not the phone locale. In English
    the pad menu button and the drawer are on the left.
  - Arabic arrows: the Back arrow now comes after the word, and the row
    chevrons point the way the row opens.
  - Splash: the theme and language line is removed. Only the wordmark and the
    Xoventic line remain.
  - One Arabic status line could appear inside an English menu. Fixed.
  - The About page and the footer show 8.1.

FIXES
  - Colour picker: it now changes the accent only. Before, it replaced the
    Daylight theme with a flat colour.
  - Invert X, Invert Y, the stick curve, the pad scale and the accent colour
    are applied again after a restart. They were saved but not reloaded.
  - Accent swatches are round, not stretched ovals.
  - The drawer title no longer sits under the status bar.
  - The status line keeps its English text and is translated at draw time, so
    a language switch never leaves a mixed line.

SECURITY
  - Signature pin: the first launch stores the signing certificate hash. If a
    different key signs the app, the app shows a warning.
  - Debuggable is off, cleartext traffic is off, backup is off, native libs
    stay uncompressed and the layout preferences carry a checksum seal.
  - The HID descriptor, the 7-byte report and report id 1 are unchanged.

SPEED
  - 500 Hz report rate, urgent button path and prompt stick writes stay the
    only mode. There is no slower option.
  - Auto-connect is always on, so the pad links to the saved host as soon as
    Bluetooth is up.

BUILD
  powershell -NoProfile -ExecutionPolicy Bypass -File build.ps1
  Every build writes the universal APK, the arm64 APK, the armv7 APK and the
  zip in release/.
