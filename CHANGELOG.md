# Changelog

All notable releases of Controlatron. Download the APKs from
[GitHub Releases](../../releases).

## v9.0-rust - 2026-12-20

The Rust rewrite of Controlatron, replacing the Java v8.1 app.

### Added
- Full native UI drawn in Rust (`tiny-skia`) with Arabic, Chinese, Cyrillic,
  Latin and Turkish text shaping (`rustybuzz` + `fontdue`).
- 9 languages: العربية, English, 中文, Español, Français, Deutsch, Português,
  Русский, Türkçe, with right-to-left layout for Arabic.
- 14 gradient themes plus 16 accent colour presets and a custom hue picker.
- 8 game presets: Default, FPS, Racing, Casual, Fighting, Retro, MOBA,
  Platformer.
- 3 button styles (Nintendo, Xbox, PlayStation) and matching stick styles,
  optional 3D button caps.
- Full feel control: deadzone, 4 response curves, stick mode (mobile/fixed),
  stick travel, knob travel, invert X/Y, A/B and X/Y swap, L/R and ZL/ZR swap,
  stick swap, haptic strength/length, report rate 125/250/500 Hz.
- Bluetooth HID gamepad bridge (report ID 1, rumble output, feature report 3),
  automatic reconnect and PC rumble to phone vibration.
- Settings screen: language, themes, sizes, presets, vibration test, startup
  options and About (developer, publisher, version, engine).
- Three APKs per release: universal, arm64-only and armv7-only.

### Changed
- Cleaner, faster pad rendering: cached static layer, dirty-rect redraws and
  8 ms frame pacing.
- Repository reorganized: `app/` (Rust app), `docs/`, `res/`, `assets/`,
  `tools/`.
- New licensing: Controlatron Source-Available License (owner: Mouhamed Dhia
  Chemkhi / Xoventic). Use the source for personal use; no selling and no use
  in projects not created by the owner.
- Arabic splash font replaced with Aref Ruqaa Bold (SIL OFL 1.1).

### Removed
- Personal-use fonts and build artefacts.

## v8.1 - Java edition (not published)

Last Java version. It is kept private on the owner's machine and is not part
of this repository. See `docs/release-notes/` for older version notes
(v4.1 to v8.1).
