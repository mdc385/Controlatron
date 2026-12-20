Controlatron v8.0 — native Bluetooth HID gamepad for Android
================================================================

APK:        Controlatron-Native-v8.0.apk
Package:    com.mouha.switchpad          (unchanged, upgrades in place)
Minimum:    Android 10 / API 29
Report:     HID report id 1, 7 bytes — LX LY RX RY hat buttons-low buttons-high
Signing:    same switchpad.keystore; keep it for clean updates

WHAT IS NEW IN 8.0
------------------
• Five finished gradient themes: Midnight, Ocean, Sakura, Forest and Daylight.
  Every screen follows the theme, including the splash and the drawer.
• Full Arabic right-to-left layout. Drawer on the right, arrows on the left,
  translated settings, statuses, dialogs, pairing help and About page.
• New Arabic splash: one large centred Arabic phrase in the supplied
  LemonBrush face, shown for 2.385 seconds on every launch.
• Launcher icon rebuilt from assets/app_icon.jpg with a smaller centred
  controller in the adaptive-icon safe zone.
• Settings, Appearance, System, Colour, Profiles and About are full-screen
  pages — no split panel, no stray scrollbar, brighter secondary text.
• Layout editor stores every control's position and size in a shareable code;
  paste a code to restore a layout, or save it as a named profile.
• Background pictures: JPG, PNG, WebP, HEIC and BMP, with preview, zoom,
  horizontal/vertical position and dim before saving.
• Focus mode hides the system bars and keeps the pad in front; hold MENU for
  three seconds to leave.
• Connection feedback: green screen-edge glow plus a short connected sound;
  red glow plus a disconnected sound.
• Tactile menu presses and three short UI sounds. Controller buttons never
  click; sounds can be disabled in Settings.
• Three controller identities (Nintendo, PlayStation, Xbox). Changing the
  preset re-registers the HID service and reconnects so Windows sees the new
  product name. Windows still maps generic HID gamepads through DirectInput;
  XInput-only titles and Epic Games need the optional ViGEm bridge.
• Security centre: package signature pin, config seal, debugger/root checks,
  secure-window option and a readable report.
• Cleaner pad: realistic 2D/3D stick art with no inner grip ring, optional
  experimental 3D buttons, cutout toggle and free stick travel.
• Stable 500 Hz report pump with a Rust core and a Java fallback.

PAIR WITH WINDOWS
-----------------
1. Turn Bluetooth on, on both devices.
2. Open Controlatron and choose Pairing (اقتران).
3. On Windows: Settings > Bluetooth > Add device.
4. Pick "Controlatron" (or the name you gave the pad).
5. Windows installs it as a HID gamepad. Steam, emulators and DirectInput
   games see it immediately.

After the first pair the app reconnects automatically. The discoverable
dialog now appears only when you start Pairing Mode, never at launch.

CONTROLS
--------
• MENU button (bottom-right of the pad): open the drawer.
• Hold MENU for 3 seconds: leave focus mode.
• Settings > Pad: layout editor, stick mode, deadzone, vibration, button
  style (flat / 3D), controller identity, theme and cutout.
• Settings > Appearance: theme, background picture, language and sounds.
• Settings > System: connection details, pairing, security report, About.

TROUBLESHOOTING
---------------
• Windows cannot find the phone: start Pairing Mode, keep the app in front,
  and make sure Nearby Devices permission is granted.
• It pairs but a game ignores it: the game may be XInput-only. Use the
  Windows bridge (ViGEmBus) or Steam Input.
• Buttons look wrong: Settings > Pad > Controller identity. Changing the
  preset re-registers the HID name and reconnects.
• Arabic text is missing: Settings > Appearance > Language > العربية.

WINDOWS TEST BENCH - ControlaTest.exe
-------------------------------------
Run:    release\ControlaTest.exe   (double-click, no install, no runtime)
Source: windows\ControlaTest\  (Rust + Win32, std only)
Rebuild: windows\ControlaTest\build.ps1

The bench shows the phone's 7-byte HID reports, the gamepad SDL3 sees, and
a live nearby-Bluetooth list. Keys: 1 2 3 tabs, T theme, L language,
F2 log. The five themes and Arabic/English match the app.

WHAT CHANGED IN THIS BUILD
--------------------------
• Settings pages are a centred, phone-width column instead of full-width
  rows stretched across a landscape screen.
• Switches are drawn by the app, so they are visible and readable on every
  Android version (the platform switch painted as an empty gap on the test
  phone).
• Theme picker: the five themes are full rows with a swatch, the name and a
  tick; very clear on both dark and light themes. The dead custom-colour
  screen is gone.
• Splash: Latin Controlatron wordmark, accent bar, the Arabic line in the
  supplied brush face, and the current theme plus language under it.
• Connection page: connection summary is readable at 13sp with real line
  spacing, and the link row shows a short state instead of a long address.
• Bigger controls in the pad and menu, fixed Arabic labels (duration, not
  linked).

FILES
-----
Controlatron-Native-v8.0.apk  — install this on the phone
Controlatron-Native-v8.0.zip  — APK + this readme
ControlaTest.exe              — the Windows test tool, run it directly
README-Native-v8.0.txt        — this file

Keep the signing key: an APK signed with a different key cannot update this
installation and would require uninstalling first.
