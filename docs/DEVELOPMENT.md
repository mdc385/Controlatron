Controlatron - Rust port plan
=============================

Goal: one Android app with the same behaviour as the Java version (v8.1),
written in Rust. The Java version is kept private on the owner's machine.

Status: not started as code. This file is the plan only. Nothing here is
built or tested yet.

What is already Rust
--------------------
The original native core (Rust, 284 lines, JNI, private):
  - HID report packing and checks          (src/protocol.rs)
  - stick curve / deadzone / rounding       (src/curve.rs)
  - JNI entry points                        (src/lib.rs)
This is the seed for the full Rust app. It builds for arm64-v8a and
armeabi-v7a with the NDK through build.ps1.

What the Java version does that must be ported
----------------------------------------------
1. Pad drawing: custom canvas, buttons/sticks art, themes, 3D mode,
   hit testing, multi-touch ownership, layout edit mode, focus mode.
2. Drawer and settings: native Android views, 4 settings tabs, profiles,
   colour picker, dialogs, SeekBar / Switch, scrolling, RTL.
3. Text: ~400 strings in English and Arabic; Arabic shaping and RTL
   layout are done by Android's text engine today.
4. Bluetooth HID device role: registerApp, SDP record, connect loop,
   sendReport at the chosen rate, heartbeat, callbacks.
5. Storage: SharedPreferences (settings, profiles, language, theme).
6. Splash animation, status/edge flashes, sounds and haptics.

The hard parts
--------------
A. Text. Android gives Arabic shaping, bidi and font fallback for free.
   In pure Rust this needs rustybuzz (shaping) + a bidi pass + a bundled
   Arabic font + a glyph atlas renderer. This is the largest single piece.
B. Drawing. Rust has no Canvas on Android. Choices:
     - wgpu + glyphon (GPU, fast, more setup), or
     - tiny-skia on a CPU buffer pushed to ANativeWindow (closer to the
       current drawing code, simpler, still fast enough for a pad).
C. Bluetooth HID. Public C API does not cover HID device role. Rust must
   call Android framework classes through JNI (BluetoothHidDevice) and
   keep a Java stub activity only for the manifest entry, or use
   NativeActivity + JNI calls for permissions and Bluetooth.
D. Input and dialogs. Text entry (controller name, profile names) needs
   Android's IME, so the Rust app still talks to Java for the keyboard.

Phases
------
Phase 0  Rust app skeleton that builds an APK and shows one drawn frame
         (NativeActivity + ANativeWindow + tiny-skia). Verify on a phone.
Phase 1  Port core + pad: themes, button art, sticks, hit testing,
         multi-touch, report sending (JNI to BluetoothHidDevice).
Phase 2  Text engine: rustybuzz + Arabic font + LTR/RTL, string table
         generated from Strings.java so both apps share one source.
Phase 3  Drawer + settings in Rust drawing, SharedPreferences through
         JNI, dialogs and keyboard through JNI.
Phase 4  Splash, sounds, haptics, animations, profiles, icons.
Phase 5  Side-by-side test with ControlatronTest and the emulator,
         then switch the release build to the Rust app.

Each phase must keep the Java app working and shippable, because the
Rust app only replaces it after Phase 5 passes.

Phase 0 state (done, tested on the emulator)
--------------------------------------------
R-Controlatron/controlatron/ is a Rust NativeActivity. It builds with
R-Controlatron/build.ps1 into release/R-Controlatron-v0.1.apk
(package com.mouha.switchpad.rust, so it installs next to the Java app).
It draws a first preview frame of the pad with tiny-skia and pushes it
to the window with ANativeWindow_lock. Seen on the x86_64 emulator.

Phase 1 state (done, tested on the emulator)
--------------------------------------------
- Real PNG artwork is embedded in libmain.so (res/drawable-nodpi, PS style)
  and drawn with tiny-skia.
- Multi-touch input: both sticks (grab circle, drag, clamp), 18 buttons
  hit-tested by nearest circle, MENU button tap (logs only for now).
- One finger owns one control; a second finger cannot steal it.
- A pressed button gets a blue ring and grows slightly; the stick knob
  follows the finger.
- Fixed cost: the static pad is rendered once into a cached layer and
  copied per frame; only pressed overlays are drawn on top.

Seen on the emulator: Ps red circle press showed the ring; dragging the
left stick moved the knob. Two-finger input was not tested (adb sends one
pointer only). Layout numbers are close to Java but not copied yet.

Not done yet: real layout table, themes and button styles, text/Arabic,
menu and settings, Bluetooth HID reports, preferences, sounds/haptics.

Phase 1.5 state (done, pixel comparison on the emulator)
--------------------------------------------------------
The pad screen is a direct port of the Java v8.1 PadView:
- Control ids, layout formulas (recompute), clamp rules, menu position and
  sizes are the same numbers as Java.
- Themes table (Midnight, ...), accent presets, light/dark palette logic,
  button styles (Nintendo / Xbox / PlayStation) and 3D caps are ported 1:1.
- Background: fill, vertical deck gradient, radial glow (premultiplied
  gradient fix for tiny-skia), PS stick wells, 18 glyphs, MENU disc with
  three lines, label text with rustybuzz + fontdue.
- Input: same hit tests, floating stick base clamp (1.90r), knob max
  (0.80r), deadzone snap 0.012, one finger per control, MOVE for all
  pointers, release on UP/CANCEL.
- Fullscreen: same calls as Java applyImmersiveMode() through JNI
  (setDecorFitsSystemWindows(false), controller.hide(7), behavior 2,
  API<30 setSystemUiVisibility fallback, short-edge cutout mode).

Checked against the Java app on the same emulator (2400x1080):
- Static pad: mean max-channel diff 4.07, 381 pixels over 24 diff out of
  2,592,000 (0.015%). Remaining diff is RGB_565 dithering in Java and
  text anti-aliasing. MENU button and label match (label bounding box
  within 1 px).
- Pressed A button (3D pressed cap): 370 pixels over 24 diff (0.014%).
- Left stick drag: knob moves the same; only timing of the adb drag
  differs by a few pixels.

Still not ported: config storage (defaults are compile-time values that
match the Java app as seen on the emulator), menu/drawer and settings
screens, profiles, colour picker, Bluetooth HID reports, splash, sounds
and haptics.

Phase 1.6 state (menu, settings, organised modules)
---------------------------------------------------
The Rust crate is split into modules:
  src/lib.rs      event loop, input routing, config load/save, redraw
  src/config.rs   Config, themes, palette, blend/colour helpers, cfg file
  src/geom.rs     pad geometry (Java recompute formulas)
  src/art.rs      embedded 48 PNGs and bitmap/circle drawing helpers
  src/text.rs     fontdue + rustybuzz text (Latin, Arabic UI, pad label)
  src/input.rs    pad touch rules (hit tests, sticks, ownership)
  src/pad.rs      pad static layer + dynamic sticks/pressed buttons
  src/platform.rs fullscreen JNI with pending-exception clearing
  src/ui.rs       side menu drawer + settings pages + widget drawing

New features in the Rust app:
- Menu drawer (MENU button or tap): same side panel design as Java
  (gradient panel, accent edge, hero card, accent SETTINGS button, rows
  with chevrons and switches). Tap the dimmed pad or X to close.
- Settings pages with 4 tabs (Pad / Look / Feel / System), English and
  Arabic RTL, mirroring the Java look: theme rows with gradient swatches,
  accent colour swatches (8 presets), stick style (auto/Nintendo/Xbox/PS),
  button style (Nintendo/Xbox/PlayStation), 3D buttons switch, stick mode
  (mobile/fixed), stick travel and knob travel sliders, invert X/Y
  switches, size sliders (pad, stick, button, menu), language switch,
  about rows and reset all settings.
- Touch UI: drag to scroll every page (inertial-free, clamped), sliders
  drag live (RTL mirrored), switches and choices apply on release,
  pressed rows trigger only when the finger stays on the row.
- Persistence: settings are saved to the app data folder as
  controlatron-rust.cfg and loaded at start. Verified: theme changed to
  Ocean, app force-stopped, relaunched, theme still applied.
- Scrim over the pad uses the Java gradient (0xE0 -> 0xB4 black) with a
  slide-in animation for the drawer and a short slide for page content.

Visually checked on the emulator (2400x1080):
- Default pad still matches the Java screenshot (mean diff 4.07,
  0.015% pixels over 24 diff).
- Arabic and English settings, all 4 tabs, scrolling, theme change,
  slider drag (pad scale 130% applied to the pad), persistence.

Still not ported: layout profiles, MOVE CONTROLS free placement, custom
colour picker, background picture, Bluetooth HID reports, sounds/haptics.

Phase 1.7 state (Bluetooth HID output, deadzone + response curve)
------------------------------------------------------------------
The Rust app now works as a real Bluetooth HID gamepad:
- R-Controlatron/android/com/mouha/switchpad/rust/HidBridge.java is a small Java
  bridge compiled with javac + d8 into classes.dex and packed in the APK.
  It owns BluetoothHidDevice registration (same SDP descriptor, report
  ID 1, rumble output report 2, feature report 3), permissions, pairing
  mode (discoverable), auto-connect to the saved/bonded PC, reconnect
  and re-register backoff, the rate-limited sender thread (125 Hz) and
  PC rumble -> phone vibration.
- Rust loads the class through the activity's Context class loader
  (GetObjectClass(activity) + getClassLoader(); the Class of
  NativeActivity itself uses the boot loader).
- src/hid.rs encodes the frozen 7-byte report in Rust (same axis math,
  deadzone and curve as the original v8.1 core) and calls
  HidBridge.send(bytes, urgent) when the pad state changes or on a 1 s
  heartbeat. Buttons and hat are urgent and bypass the rate limit.
- Control -> HID mapping matches Java bitFor()/setDpad(): A,B,X,Y,
  L,R,ZL,ZR,PLUS,MINUS,HOME,CAPTURE,L3,R3 and the 8-way hat from the
  D-pad. Invert X/Y and module deadzone/curve are applied.
- Menu status card now shows the live link state (starting, ready to
  pair, connected, disconnected, Bluetooth off, permission needed, no
  adapter, error) in Arabic and English, and a new PAIR A PC button
  enters pairing mode.
- Feel tab adds a Deadzone slider (0-30%) and a Response curve choice
  (Linear / Precision / Responsive / Turbo). Both are saved in
  controlatron-rust.cfg and used by the HID encoder. Config defaults:
  deadzone 8%, curve Responsive (2), same as Java.
- Manifest adds BLUETOOTH / BLUETOOTH_ADMIN (<=30), BLUETOOTH_CONNECT,
  BLUETOOTH_ADVERTISE, VIBRATE and hasCode=true; version 0.2-rust.
- build-rust.ps1 now runs javac + d8 and adds classes.dex to the APK.

Checked on the emulator (Android 15 / API 35, 2400x1080):
- Permission dialog appears once, HID service connects and registerApp
  succeeds (state 7 -> 3 Ready), no crash in logcat.
- Menu shows the ready status and the PAIR A PC button; Feel tab shows
  the deadzone slider and curve choices; PAIR A PC does not crash.
- Not checked: a real HID connection to a PC (no host on the emulator),
  report delivery to Windows, rumble, and a real phone.

Still not ported: layout profiles, MOVE CONTROLS free placement, custom
colour picker, background picture, sounds/haptics, controller rename UI.

## Phase 1.8 - scroll, input isolation, smoother animation, stability, rate

- Settings now scroll as one whole page: header, title, tabs and content are
  drawn into one tall offscreen pixmap and blitted at `slide - scroll`, so
  the header scrolls away like the rest of the page. Hit rects are shifted by
  the same offset (they move off-screen with the header). Menu scroll, tab
  scroll positions and drag-to-scroll on non-slider rows are unchanged.
- UI/input isolation: while any UI screen is open every motion event calls
  `input.release_all`, UI touches never reach the pad input, and a finger
  that closed the UI is ignored (`pad_block`) until its Up/Cancel. Tapping a
  UI control does not press a pad control behind it and leaves nothing stuck
  after the drawer closes.
- Open/slide animation is time based (`Instant` + duration, ease-out cubic,
  240 ms menu / 220 ms settings) instead of a fixed per-frame step, with the
  poll timeout dropped to 8 ms while animating.
- Stability: config save is atomic (temp file + rename); Java bridge sender
  is one persistent thread (idempotent start, join only on shutdown, no
  stop/start race on disconnect); permission auto-requests are capped at 2
  with an 8 s backoff (reset by PAIR A PC); callbacks ignore events after
  destroy; JNI exceptions in platform calls are cleared and logged.
- Speed: Report rate setting in the Feel tab (125 / 250 / 500 Hz, default
  500 Hz = 2 ms sender interval), stored in config (`report_rate`) and passed
  to `HidBridge.setRate(ms)`; buttons/hat stay urgent (sent immediately).
- PC side: `windows/build-shim.ps1` now also finds the LLVM bundle under
  `%LOCALAPPDATA%\DSKartRecompiled\herramientas\llvm\bin\gcc.exe`, and the
  MKW SDL3 shim DLL builds: `windows/build/SDL3_shim_v3.dll` (136192 bytes).
  It was not installed (game folder was not found on this machine) and not
  run with the game. Basic Windows/Steam use needs no DLL: Windows sees the
  pad through its built-in Bluetooth HID driver.

Checked on emulator (API 35, 2400x1080):
- Settings header scrolls off when swiping up; scrolling back to top shows
  the header again. Report rate row shows 500 Hz selected by default; tapping
  250 Hz logs "config changed and saved".
- Feel tab deadzone slider, curve row and report rate row all present.
- HID bridge with new Java code: state 0 -> 7 -> 3 (Ready) after permission.
- Tapping UI controls, closing settings and menu leaves the pad with no
  pressed buttons. No crash / Fatal / AndroidRuntime errors in logcat.
- Not checked: real PC/phone, rumble, shim DLL with Mario Kart World,
  perceived animation smoothness on a real device (time-based code only).

## Phase 1.9 - splash screen (beta4-Rust)

- New `src/splash.rs`: exact port of Java v8.1 `SplashView`. Opens every
  launch in the current theme, accent and language; 24x14 pixel mosaic
  (java.util.Random(0x5EED) sequence), vertical bg -> bgBottom deck, Roboto
  Black wordmark (0.150 * min(w,h), tracking -0.02), accent bar, and the
  Xoventic line (Arabic brush font "بواسطة زوفنتيك" or English
  "POWERED BY XOVENTIC" with 0.14 tracking). Timing: 760 ms decelerate
  fade-in, hold to 1925 ms, 460 ms fade-out (total 2385 ms). The clock starts
  on the first drawn frame. Pad touches are ignored while the splash is up.
- `text.rs` adds bundled Roboto Black / Roboto Medium and the LemonBrush
  Arabic font, plus `draw_face` with letter spacing.
- Version is now `beta4-Rust` (versionCode 4); build output is
  `release/Controlatron-Rust-beta4.apk`.
- Checked on emulator (API 35, 2400x1080): splash shows on every launch,
  Arabic and English variants render, then the pad appears. English splash
  vs Java v8.1 capture: background/mosaic/wordmark/bar mean max-channel diff
  0.63, 0% pixels >24, max 9; wordmark bbox within 1-2 px. Arabic brush line
  renders shaped and centered. No crash in logcat.
- Not checked: real phone, other themes/languages on device, perceived
  smoothness of the fade on hardware.

## Phase 1.10 - tutorial, haptics, version/reset touches

- First-run tutorial (4 pages, Arabic/English) after the splash, same layout
  and copy as Java v8.1: dim scrim, centered gradient card, "1 / 4" count,
  title, wrapped body, page dots, SKIP outline and NEXT/START filled buttons.
  `seen_intro` is saved in the config; the tutorial shows once and is skipped
  on later launches. Pad input is blocked while it is open.
- Touch haptics: new `haptics` config flag (default on) with a "Touch haptics"
  row in the Feel tab. A new pad button press calls `HidBridge.haptic(14, 165)`
  (Vibrator one-shot, same feel as Java buzz()).
- Version text updated: menu footer "Controlatron Rust beta4 - pad v8.1",
  System > About shows "beta4-Rust". Reset all settings was already present
  in System tab and stays. versionCode 5, versionName beta4-Rust.
- Checked on emulator (API 35): tutorial shows after splash, all 4 pages
  navigate, START closes it and saves seen_intro=1, relaunch goes straight to
  the pad; Feel tab shows the haptics toggle; About shows beta4-Rust; no
  crash in logcat. Not checked: real vibration feel (emulator has no
  vibrator), real phone.

## Phase 1.11 - faster animation, hot orange icon, extra settings

- Animation speed: splash is now 420 ms fade-in, hold to 1150 ms, 320 ms
  fade-out (total 1470 ms, was 2385 ms). Menu open 150 ms, settings open
  140 ms (were 240 / 220 ms).
- App icon: same old white gamepad glyph and rounded tile layout, now on a
  hot orange gradient (#FF9600 to #FF2E00). Adaptive background XML is an
  orange gradient; legacy mipmaps, round icons, About icon and Windows .ico
  regenerated by tools/_make_icon.py.
- New features: 16 accent colour swatches (two rows of 8, adds hot orange,
  hot pink, cyan, lime, rose, teal, magenta, slate); "Menu button on the
  left" toggle in Feel tab (moves the round MENU button to the other side);
  "Show splash screen" toggle in System > Startup (saved in config).
- Fix: "Reset all settings" no longer resets seen_intro, so the tutorial
  does not reappear after a reset.
- Checked on emulator (API 35): Android splash shows the orange icon, app
  starts with no crash, System tab shows Startup toggle, Look tab shows
  16 swatches in two rows. Not checked: real phone, real HID link.

## Phase 1.12 - ultra-fast UI and extra settings

- Text engine caches shaped runs (rustybuzz) and rasterized glyph bitmaps (fontdue); integer alpha blend.
- Settings and menu content are built once into a cached pixmap and reused every frame; only scroll offset and slide change. Settings background is cached too and the pad behind the opaque settings page is not drawn.
- Present copies rows with memcpy (RGBA_8888 byte order matches the frame).
- Menu/settings slide 90 ms, event poll 4 ms while animating, fling scroll with momentum on settings and menu.
- Tap during splash skips it.
- New settings: haptic strength slider (20-100 %), swap A/B and X/Y, swap left/right sticks, Statistics card (reports sent, send failures, link state).

## Phase 1.13 - more customization, Back key, Android stability

- Themes: 7 now (added Sunset and Mono).
- New settings: custom accent hue slider, haptic length slider (5-60 ms), swap L/R and ZL/ZR, keep screen on.
- Android Back key: closes tutorial, settings back to menu, menu back to pad.
- Config is saved on Pause and Stop as well as on change.
- Bluetooth link retries at once when the app resumes (HidBridge.refresh).
- Panic hook writes the panic text to logcat.
- Touch scroll slop scales with screen density.
- Keep screen on uses WindowManagerFlags.KEEP_SCREEN_ON on every Android version.

## Phase 1.14 - Chinese language, presets, more themes, tutorial replay

- Chinese (Simplified) UI language: menu, all 4 settings tabs, tutorial, status lines, pad MENU label. Language row now has العربية / English / 中文. Config key `chinese`; old configs keep working.
- Bundled static Noto Sans SC subsets (regular + bold, OFL) with the Chinese UI glyphs. The system CJK font on Android 15 is a variable font and fontdue rasterized some glyphs wrong, so the app no longer depends on it.
- Text wrapping breaks between Chinese characters (hints and tutorial).
- 3 new themes: Cyber, Ice, Ember (10 themes total) with Arabic and Chinese names.
- Game presets card in the Pad tab: Default, FPS, Racing, Casual. Presets change deadzone, curve, stick range/knob, floating mode, swaps and report rate only.
- System tab: "Show tutorial again" button; Statistics card: "Reset counters" (HidBridge.resetStats).
- Short haptic tick on UI button taps (uses the haptic strength and length settings).
- Checked on emulator (API 35): Chinese menu/settings/tutorial render correctly, language switch 中文 -> English -> العربية works, presets grid shows,   tutorial replay works, no crash. Not checked: real phone, real HID link, haptic feel.

## Phase 1.15 - saved profiles, more presets/themes, fixes

- Saved profiles: System tab has 3 slots, each with Save and Load pills. Save
  writes `profile1.cfg`..`profile3.cfg` next to the main config. Load copies
  the theme, look, feel and sizes from the slot and keeps the current
  language. A short toast pill shows saved / loaded / empty.
- 2 more game presets: Fighting and Retro (6 total, 2-column grid).
- 2 more themes: Royal and Mint (12 total) with Arabic and Chinese names.
- Menu status card shows `PC: <name>` when a host is connected.
- Light haptic tick when a slider steps to a new value (throttled to 70 ms).
- Fix: config is written once after changes settle (350 ms) instead of on
  every slider frame; still flushed on Pause/Stop and on exit.
- Fix: Reset all settings keeps the chosen language (and seen_intro).
- Fix: Chinese settings breadcrumb shows the Chinese theme name.
- Rebuilt the bundled Noto Sans SC subsets with all new Chinese glyphs.
- Checked on emulator (API 35): 6 presets in Pad tab, 12 themes in Look tab,
  Chinese profiles UI, Save slot 1 toast, change theme, Load slot 1 restores
  theme and saves, Load empty slot 3 shows empty toast, Reset all settings
  keeps Chinese and returns to Midnight, no crash. Not checked: real phone,
  real HID link, slider haptic feel, English/Arabic toast text on device.

## Phase 1.16 - v9.0: speed pass, nine languages, more themes and presets

- Languages: new `src/i18n.rs` with 9 UI languages (Arabic RTL, English,
  Simplified Chinese, Spanish, French, German, Portuguese, Russian, Turkish).
  Config stores a single `lang` index; old configs with only `arabic=` and
  `chinese=` still load. Language picker is a 3x3 grid with native names.
  All UI strings, tutorial pages, toasts, status lines, tabs, curve names,
  theme names and the pad MENU label are translated.
- Speed: pad frames now restore and repaint only the dirty rectangles of
  sticks and pressed buttons instead of copying the full 2400x1080 layer;
  overlays (menu, tutorials, splash) still force a full pad repaint.
  `ANativeWindow_setBuffersGeometry` runs only when the size changes.
  HID reports reuse one global JNI byte array instead of allocating one per
  report (Java copies the bytes inside `send`). UI blit walks rows with
  4-byte chunks and skips transparent pixels; animation poll is 8 ms (~120
  fps) while input events still wake the loop at once.
- Features: 2 themes (Neon, Nord) -> 14 total; 2 presets (MOBA, Platformer)
  -> 8 total; "Test vibration" button in Feel tab; About shows Developer
  (mdc385) and version 9.0-Rust.
- Version: versionName 9.0-Rust, versionCode 6, output
  `release/Controlatron-Rust-v9.0.apk`. App author metadata and README/
  LICENSE credit only mdc385.
- Bundled Noto Sans SC subsets regenerated with the new Chinese glyphs.
- Checked: cargo check, release build for 3 ABIs, emulator language
  switches and pad dirty-rect restore (see release notes).
