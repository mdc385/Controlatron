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
- No telemetry, analytics, ads, trackers or third-party network calls exist
  in the app. Controlatron has no INTERNET permission.

## App permissions

| Permission | Why it is needed |
| --- | --- |
| `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE` (Android 12+) | Register and run the Bluetooth HID device |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` (Android 11 and older) | Same, older permission model |
| `VIBRATE` | Haptic feedback and rumble from the PC |

There are no other permissions. The app stores settings only in its private
app data folder and sends HID reports only to the paired computer.

## Supported versions

Only the latest release (`v9.0-rust`) receives fixes.
