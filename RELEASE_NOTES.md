# StormReady 1.4.0 — Android release

StormReady 1.4.0 focuses on clearer wording and complete Spanish translations across the active screens.

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household make a plan, keep supplies current, coordinate with one another, and review official guidance without requiring an account.

## Highlights

- **Clearer copy:** onboarding, Home, Prepare, Map, Updates, Power, QR transfer, and Settings use shorter, active sentences. Safety notices, limits, and numbers are unchanged.
- **Spanish on every active screen:** Kit, Go-bags, Medical, Contacts, Drills, Readiness, Updates, and Settings now show Spanish when Spanish is selected. This covers filters, dialogs, units, item names, drill questions and answers, and relative dates.
- **Readiness summary in Spanish:** factor labels, reasons, and summary text follow the selected language.
- **Build fix:** debug builds on a fresh machine or CI runner finish without a missing debug keystore error.

## APK variants

| File | Architecture | Best for |
|---|---|---|
| `StormReady-1.4.0-arm64-v8a.apk` | `arm64-v8a` | Most modern Android phones and tablets |
| `StormReady-1.4.0-armeabi-v7a.apk` | `armeabi-v7a` | Older 32-bit ARM devices |
| `StormReady-1.4.0-x86_64.apk` | `x86_64` | Android emulators and 64-bit Intel devices |
| `StormReady-1.4.0-universal.apk` | All three | Devices with an unknown CPU architecture |

## Limitations

- StormReady is a planning aid, not an emergency alert authority; official local guidance is final, and shelter availability should be confirmed with local authorities.
- Automated evacuation-zone lookup is available for Florida only.
- Offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- New map downloads, address search, shelter refreshes, and some official lookups require an internet connection. Location is requested only after a location-based action.
- Some older unused screens remain English only.

## Validation

Gradle unit tests, the debug build, and the release build pass. Device-only flows (airplane-mode routing, notifications, QR transfer, and accessibility) still need manual checking.

Detailed release notes: [`docs/release-notes-android-1.4.0.md`](docs/release-notes-android-1.4.0.md).
