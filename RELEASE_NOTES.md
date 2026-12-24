# StormReady 1.3.0 — Android release

StormReady 1.3.0 is the first release of the native Kotlin and Jetpack Compose Android app as the default version of StormReady. The old Expo app is removed, and the Gradle project is at the repository root.

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household make a plan, keep supplies current, coordinate with one another, and review official guidance without requiring an account.

## Highlights

- **Five-step onboarding:** language, household details, home location, evacuation zone, and ready summary.
- **Shared home location:** one address and coordinate pair used by Home, Updates, zone lookup, shelters, and maps. Home prompts for a location if onboarding skips it.
- **Household planning:** household details, preparedness days, pets, vehicle, medical and accessibility needs, and evacuation zone.
- **Supply tracking:** emergency kit, inventory quantities, purchase and expiration dates, and seasonal rotations.
- **Go-bags:** organize grab-and-go items by household member and see what is still missing.
- **Medical planning:** medications, refill dates, refrigerated items, device backup power needs, and medical contacts.
- **Communication plans:** contacts, meeting places, and check-in instructions.
- **Preparedness drills:** offline scenarios that turn answers into practical next steps.
- **Readiness summary:** weighted preparedness score, top gaps, and seasonal priorities.
- **Map and local guidance:** nearby shelters, evacuation zones, offline map areas, and on-device route guidance within saved road coverage. Map opens at the saved home location.
- **Updates:** alert checks using the saved home location or an entered address, with the shared location editor.
- **Backup power:** embedded offline power planner under the Power tab.
- **Plan transfer:** export or import a plan file, or transfer to another device by QR code.
- **New app icon:** adaptive launcher icon generated from `stormready.png`.
- **Navigation polish:** five bottom tabs (Home, Prepare, Map, Updates, Power); Settings opens from the Home gear icon; bottom tab ripple stays without the gray square highlight.
- **English and Spanish**, light and dark themes, local reminders, and plan export/import.

## APK variants

| File | Architecture | Best for |
|---|---|---|
| `StormReady-1.3.0-arm64-v8a.apk` | `arm64-v8a` | Most modern Android phones and tablets |
| `StormReady-1.3.0-armeabi-v7a.apk` | `armeabi-v7a` | Older 32-bit ARM devices |
| `StormReady-1.3.0-x86_64.apk` | `x86_64` | Android emulators and 64-bit Intel devices |
| `StormReady-1.3.0-universal.apk` | All three | Devices with an unknown CPU architecture |

## Limitations

- StormReady is a planning aid, not an emergency alert authority; official local guidance is final, and shelter availability should be confirmed with local authorities.
- Automated evacuation-zone lookup is available for Florida only.
- Offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- New map downloads, address search, shelter refreshes, and some official lookups require an internet connection. Location is requested only after a location-based action.
- Some catalogs, readiness details, and translations are still being completed.

## Validation

Gradle unit tests and the debug build pass. Device-only flows (airplane-mode routing, notifications, QR transfer, and accessibility) still need manual checking.

Detailed release notes: [`docs/release-notes-android-1.3.0.md`](docs/release-notes-android-1.3.0.md).
