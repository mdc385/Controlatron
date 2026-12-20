Controlatron v6.1 - cleaner drawer, saved devices, PS4 glyphs, faster sticks.
APK: Controlatron-Native-v6.1.apk
Minimum: Android 10 / API 29.
Keep the same signing key and package com.mouha.switchpad for clean upgrades.

NEW
- Saved devices page: every paired PC, phone or peripheral, with its live state.
  Tap a row to connect or disconnect, star it to make it the favourite, block it
  so it never auto-connects again, or remove it and its pairing.
  Favourites are tried first on auto-connect; blocked devices are skipped.
- EXIT APP button at the bottom of the drawer.
- Close (X) button at the top of the drawer.

CHANGED
- The PLAY button, the "C" logo square and the brand block are gone. The drawer
  starts with MENU and the status card; a tap on the dimmed game area closes it.
- Pair and Settings are now small round icon buttons (link and gear) instead of
  two wide cards.
- Labels and their values no longer touch: every row keeps a 12 dp gap and the
  value is capped and ellipsized.
- PlayStation face buttons are redrawn as true PS4 symbols: green triangle on
  top, pink square on the left, red circle on the right, blue cross at the
  bottom, on a white button with a soft shadow and thin rim.

FASTER
- The sender waits with parkNanos instead of Thread.sleep, so a report leaves
  within a fraction of a millisecond instead of rounding up to the next tick.
- A stick move sends straight from the touch thread when the 2 ms slot is free
  (no thread wake), and the sender thread still covers any failed write.
