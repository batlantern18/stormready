# StormReady Native Android 1.0.0-alpha.2

This is the first alpha preview of StormReady's native Android app, built with Kotlin and Jetpack Compose. It is a separate Android implementation from the Expo app.

## Included

- Household setup and the six main tabs: Home, Prepare, Map, Updates, Power, and Settings.
- Household preparedness planning, checklists, emergency kit inventory, go-bags, medical details, contacts, drills, and backup power planning.
- Offline map browsing and saved-area routing, shelter lookup, alert lookup, and evacuation-zone guidance.
- Dark and light themes, English and Spanish copy, local reminders, JSON plan transfer, and QR transfer.
- A floating, icon-only toolbar with a scrub label above the bar.

## Changes since 1.0.0-alpha.1

- Drills page: removed the duration/question-count subtext from drill cards.
- Drills page: each drill card now has a rounded-square play button (using the svgicons.com “Button Play Remix” icon) next to the scenario title; the full-width “Start practice” button was removed.
- Drills page: fixed a crash that occurred when opening the Drills page (invalid vector drawable for the play icon was replaced with a valid Android vector resource).
- Toolbar: replaced an unused `BoxWithConstraints` scope with a plain `Box` to clear a lint error.

## Alpha notes

- Android only. This build is an alpha and is not intended as a production release.
- Native plan-transfer files are not yet compatible with the Expo app's transfer format.
- Some catalogs, readiness details, and translations are still being brought to parity with the Expo app.
- Shelter status and emergency guidance should be checked with local authorities.
- Plan and map data are stored locally on the device.

Install `StormReady-native-android-alpha.apk` on an Android device. Android may ask you to allow installation from the source you used to download the APK.
