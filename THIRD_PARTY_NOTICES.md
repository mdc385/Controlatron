# Third-Party Notices

Controlatron's original code, artwork, icons, sounds, design and text are
© 2026 Mouhamed Dhia Chemkhi (Xoventic) and licensed under the project
[LICENSE](LICENSE). The project uses the following open-source components
and fonts; each stays under its own license.

## Rust crates (app)

| Crate | License | Use |
| --- | --- | --- |
| `tiny-skia` | BSD-3-Clause | 2D software rendering |
| `rustybuzz` | MIT | Arabic / complex text shaping |
| `fontdue` | MIT | Font rasterization |
| `android-activity` | Apache-2.0 OR MIT | NativeActivity event loop |
| `android_logger` | Apache-2.0 OR MIT | Logcat output |
| `log` | Apache-2.0 OR MIT | Logging facade |
| `ndk-sys` | Apache-2.0 OR MIT | NDK bindings |
| `jni-sys` | Apache-2.0 OR MIT | JNI bindings |

## Fonts

| Font | License | Where |
| --- | --- | --- |
| Roboto (Medium, Black) | Apache-2.0 | `assets/Roboto-*.ttf` |
| Noto Sans SC subset (Regular, Bold) | SIL OFL 1.1 | `res/font/notosanssc_*.ttf` |
| Tajawal (Regular, Bold) | SIL OFL 1.1 | `res/font/tajawal_*.ttf` |
| Aref Ruqaa Bold | SIL OFL 1.1 | `assets/ArefRuqaa-Bold.ttf` (`assets/OFL-ArefRuqaa.txt`) |

The Noto Sans SC subsets are generated from the Google Fonts variable font
by `tools/update-cjk-fonts.py`. Fonts are not sold and are redistributed
under their original licenses.

## Build tools (not part of the app)

Android SDK Build-Tools, Android NDK, OpenJDK, Rust toolchain, Gradle-free
build scripts; these are used to build the project and are not included in
this repository.
