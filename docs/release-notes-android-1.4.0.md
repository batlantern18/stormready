# StormReady 1.4.0 — Android release notes

**Version:** 1.4.0 (versionCode 4) · **Package:** `com.stormready.android` · **Minimum Android:** 8.0 (API 26)

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household make a plan, keep supplies current, coordinate with members, and check official local guidance. Plan data stays on the device; there is no account.

This release focuses on clearer wording and complete Spanish translations across the active screens.

## Highlights

- **Clearer copy across the app:** onboarding, Home, Prepare, Map, Updates, Power, QR transfer, and Settings now use shorter, active sentences. Safety notices, limits, and numbers are unchanged.
- **Spanish on every active screen:** Kit, Go-bags, Medical, Contacts, Drills, Readiness, Updates, and Settings now show Spanish text when Spanish is selected. This includes filters, dialogs, unit labels, item names, drill questions and answers, and relative dates.
- **Readiness summary in Spanish:** factor labels, reasons, and summary text in the readiness score now follow the selected language.
- **Build fix:** debug builds on a fresh machine or CI runner now finish without a missing debug keystore error.

## Included APKs

| File | Best for |
|---|---|
| `StormReady-1.4.0-arm64-v8a.apk` | Most modern Android phones and tablets (64-bit ARM) |
| `StormReady-1.4.0-armeabi-v7a.apk` | Older 32-bit ARM devices |
| `StormReady-1.4.0-x86_64.apk` | Android emulators and 64-bit Intel devices |
| `StormReady-1.4.0-universal.apk` | Devices where the CPU architecture is unknown; includes all three ABIs |

Install one APK on an Android device. Android may ask you to allow installation from the source you used to download the APK.

## Changes since 1.3.0

- Rewrote user-facing copy on all active screens to be shorter and more direct.
- Added Spanish translations for Kit, Go-bags, Medical, Contacts, Drills, Readiness, Updates, and Settings.
- Localized Kit item names, units, filters, and dialogs, and Go-bag templates and fields.
- Localized drill scenario titles, questions, answers, recent practice, and relative dates.
- Localized readiness factor labels, reasons, and summary text.
- Updated tests to match the new copy.
- Fixed the CI debug build by letting the Android plugin create the debug keystore and adding a keystore step to both workflows.

## Known limitations

- StormReady is a planning aid, not an emergency alert authority. Follow current directions from local emergency management and confirm shelter availability before traveling.
- Automated evacuation-zone lookup is available only in Florida; elsewhere use the zone published by your local authority.
- Offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- Only one saved map area is managed at a time. Address geocoding and new map downloads need an internet connection.
- U.S. shelter data may come from FEMA; Mexico listings may rely on community-mapped data.
- State alerts and official lookups need an internet connection; location permission is requested only after a location-based action.
- Some older unused screens remain English only.

## Verification

- Gradle unit tests passed: `./gradlew :app:testDebugUnitTest`
- Debug build passed: `./gradlew :app:assembleDebug`
- Release APKs built for all four variants and checked for the expected ABIs and version metadata.
