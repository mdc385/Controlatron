# Security Policy

## Reporting a vulnerability

Please report security issues privately using GitHub's **Report a
vulnerability** form on the Security tab of this repository, or contact the
owner through GitHub: [@mdc385](https://github.com/mdc385).

Do not open a public issue for a security problem. Please include the app
version, Android version, phone model and the steps to reproduce.

## Secrets and private data

This repository is public and contains no secrets:

- No signing keystore, password, token or API key is committed. The release
  keystore (`switchpad.keystore`) stays on the owner's machine only and is
  ignored by `.gitignore`.
- Signing passwords are read from the `SWITCHPAD_KS_PASS` environment
  variable; they are never written into a script.
- No personal computer paths, usernames or machine-specific folders are
  committed. Build scripts find the Android SDK, NDK and JDK from
  environment variables or standard install locations.

## App network use and privacy

- No telemetry, analytics, ads, trackers or crash reporters exist in the app.
- The only network use is the update check: the app reads
  `https://api.github.com/repos/mdc385/Controlatron/releases/latest`, and
  when you tap the update row it downloads the official APK from
  `https://github.com/mdc385/Controlatron/releases/...`.
- Only HTTPS URLs on GitHub hosts are allowed for the update check and
  download (including GitHub's content CDN after redirects).
- The downloaded APK must have the `com.mouha.switchpad.rust` package name and
  a valid signer before it is handed to the installer. A file with a wrong
  package name or no valid signer is rejected and deleted.
- Update downloads are verified by size and installed by Android's
  `PackageInstaller`. Android shows the install confirmation and checks the
  APK signature (it must match the installed Controlatron key).
- Cleartext network traffic is disabled for the app (`usesCleartextTraffic="false"`).
- Bluetooth HID connections are accepted only from paired (bonded) devices; a
  non-bonded device is disconnected at once, and manual connect requests are
  checked for a valid address and bond state.
- Idle snooze (off after 1-30 minutes set by the user, on by default after
  5 minutes) stops sending input reports after a neutral report and wakes on
  touch.
- If a release uses a new signing key, the app does not install it over the
  old version. It saves the downloaded APK to the public Downloads folder
  and offers to open Android's uninstall dialog for the old app.
- Settings are stored only in the app's private data folder.

## App permissions

| Permission | Why it is needed |
| --- | --- |
| `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE` (Android 12+) | Register and run the Bluetooth HID device |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` (Android 11 and older) | Same, older permission model |
| `VIBRATE` | Haptic feedback and rumble from the PC |
| `INTERNET` | Check GitHub for a new release and download its APK |
| `REQUEST_INSTALL_PACKAGES` | Hand the downloaded official update to Android's installer (Android always asks you to confirm) |
| `SYSTEM_ALERT_WINDOW` | Only so Android allows the app to reopen itself after the update (Android 15+ blocks background reopen without it). The app draws no overlay and opens no window over other apps. |

There are no other permissions.

## Supported versions

Only the latest release (`v9.12-rust`) receives fixes.

Signing key: v9.3-rust and later use a new release key. v9.2-rust and older
releases used the previous key and cannot be updated in place; remove the
old app once and install the v9.3 APK.
