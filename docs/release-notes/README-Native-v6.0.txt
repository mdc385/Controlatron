Controlatron v6.0  -  UI, language, Bluetooth and stability release
====================================================================

APK:      Controlatron-Native-v6.0.apk
Package:  com.mouha.switchpad  (same signing key, clean upgrade)
Minimum:  Android 10 (API 29)
Target:   Android 16 (API 36)

WHAT CHANGED
------------
Menu and settings redesign
  * Wider touch targets, real spacing between rows, and action buttons that
    keep a readable width instead of stretching across a landscape phone.
  * Settings use a centred content column (max 660 dp) so nothing looks wide
    and empty on a 6.5" phone.
  * Three settings pages behind one segmented bar: Pad, Look, System.
  * New About screen: version, device, Android level, native core, privacy.

Themes
  * 21 themes instead of 25: 18 still colours, RGB and RGM animate their
    accent live, and Custom still follows your own colour.
  * Old theme indexes are moved once, so an upgrade keeps your colour.

English and Arabic
  * Full English / Arabic switch in Settings > System > Language.
  * Arabic uses the Tajawal typeface and the whole UI flips to RTL.
  * Every panel, hint, dialog and the tutorial are translated.

First run
  * Pixel-fade splash with the Controlatron wordmark and "Powered by Xoventic".
  * Four-page tutorial card. It is shown once; SKIP ends it.
  * Bluetooth permission is asked after the tutorial, not on top of it.

Controller
  * All sounds are removed. The APK no longer builds WAV clips and the Rust
    core dropped the sound module.
  * Haptics are rebuilt: shaped click + tick per button type, longer tick for
    shoulders, lighter tick for the d-pad, and a strength setting.
  * PC rumble uses a thud + tick envelope with a 55 ms floor.
  * MOVE CONTROLS now snaps to a grid (40 x 25) and shows guide lines, so two
    buttons can be aligned exactly.
  * Button style is chosen by looking at the glyphs: Nintendo shows X Y A B
    circles, Xbox and PlayStation show their own art. No text-only option.

Bluetooth
  * The host is identified as WINDOWS / ANDROID / LINUX / HOST from its name
    and class, and shown in the drawer.
  * A second phone is now a valid reconnect target (it was PC-only).
  * ACL connect / disconnect events trigger an immediate reconnect instead of
    waiting for the 5 s watchdog. Backoff floor 300 ms, ceiling 3 s.
  * The "make visible" dialog is asked once per app run, not on every
    reconnect.

Icon
  * New app icon from app_icon.jpg, replacing the old one in place.

Project
  * windows/lab-rust: the Windows test bench is now a full Rust app
    (ControlatronLab.exe) with a new design. Build: windows\lab-rust\build.ps1
  * Removed build output and temporary files; .gitignore added; git repository
    started.

NOTES AND LIMITS
----------------
* Android 17 is not released. API 37 exists as a preview in the SDK; this
  build targets API 36 and runs on every Android from 10 up.
* The HID input report is still report ID 1, 7 bytes. Report IDs 2 (rumble)
  and 3 (identity) are unchanged. Changing them would break the shim and the
  games that already work.
* Bluetooth HID is the only transport Android offers for this. No extra
  protocol was added, because a second transport would need a companion app
  on the host.
* The Windows Rust lab needs SDL3.dll (from the game folder or MKW_DIR) to
  show the gamepad. Without it, it still shows the raw HID report.
