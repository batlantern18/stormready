# StormReady 1.3.0 — Android release notes

**Version:** 1.3.0 (versionCode 3) · **Package:** `com.stormready.android` · **Minimum Android:** 8.0 (API 26)

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household build a plan, keep supplies current, coordinate with members, and check official local guidance. Plan data stays on the device; there is no account.

This release makes the native Kotlin and Jetpack Compose Android app the default version of StormReady. The old Expo app has been removed from the repository, and the Gradle project now lives at the repository root.

## Highlights

- **Five-step onboarding:** language, household details, home location, evacuation zone, and a ready summary with kit water estimate, zone status, and checklist progress.
- **One shared home location:** the address and coordinates saved during onboarding or from Home are used by Home, alerts, zone lookup, shelters, and maps. Home prompts for a location when the onboarding step is skipped.
- **Preparedness planning:** household details, checklist, emergency kit inventory, go-bags, medical needs, communication plan, drills, and readiness summary.
- **Home location card:** see the saved address on Home and change it from the same card.
- **Updates:** alerts now use the saved home location or an entered address, and the same location editor updates the saved address.
- **Map and local guidance:** offline OpenFreeMap/MapLibre basemaps in light and dark styles, saved map areas, on-device road routing, shelter lookup, and Florida evacuation-zone lookup. The Map tab starts at the saved home location and prefills the area search from the home address.
- **Backup power:** embedded offline planner under the Power tab for device runtime, batteries, generators, and outage planning.
- **Plan transfer:** export or import a `.stormready-plan` file, or transfer a plan by QR code.
- **App icon:** new StormReady shield and tornado icon from `stormready.png`, with adaptive icons for Android 8+.
- **Navigation updates:** five bottom tabs (Home, Prepare, Map, Updates, Power). Settings opens from the gear icon on Home, and the Settings header has a Home button. Bottom tab ripple is kept without the gray square highlight.
- **Languages and themes:** English and Spanish copy in the main flows, with light and dark themes.
- **Build outputs:** APKs are now packaged for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and universal devices.

## Included APKs

| File | Best for |
|---|---|
| `StormReady-1.3.0-arm64-v8a.apk` | Most modern Android phones and tablets (64-bit ARM) |
| `StormReady-1.3.0-armeabi-v7a.apk` | Older 32-bit ARM devices |
| `StormReady-1.3.0-x86_64.apk` | Android emulators and 64-bit Intel devices |
| `StormReady-1.3.0-universal.apk` | Devices where the CPU architecture is unknown; includes all three ABIs |

Install one APK on an Android device. Android may ask you to allow installation from the source you used to download the APK.

## Changes since 1.2.0

- Replaced the Expo app with the native Kotlin/Jetpack Compose Android app as the only app in the repository.
- Added the five-step onboarding flow with the new home-location step.
- Added the shared home location editor and home-location card on Home.
- Updated Updates, zone lookup, shelters, and the Map tab to use the saved home location.
- Moved Settings from the bottom tabs to the Home gear button, with a Home button in the Settings header.
- Fixed the bottom tab highlight so the ripple remains and the gray square box is gone.
- Added the new StormReady app icon and adaptive launcher icons.
- Added ABI-split release builds for ARM64, ARM32, x86_64, and universal APKs.

## Known limitations

- StormReady is a planning aid, not an emergency alert authority. Follow current directions from local emergency management and confirm shelter availability before traveling.
- Automated evacuation-zone lookup is available only in Florida; elsewhere use the zone published by your local authority.
- Offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- Only one saved map area is managed at a time. Address geocoding and new map downloads need an internet connection.
- U.S. shelter data may come from FEMA; Mexico listings may rely on community-mapped data.
- Some catalogs, readiness details, and translations are still being completed.
- State alerts and official lookups need an internet connection; location permission is requested only after a location-based action.

## Verification

- Gradle unit tests passed: `./gradlew :app:testDebugUnitTest`
- Release APKs built for all four variants and checked for the expected ABIs and version metadata.
