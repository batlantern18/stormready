# StormReady

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household build an emergency plan, keep supplies current, coordinate with one another, and check official local guidance. Plan data stays on the device; there is no account, and no server stores it.

The Android-only Kotlin implementation is in [`native-android/`](native-android/README.md). The Expo source remains in the repository as the feature and data migration reference while native parity is completed.

StormReady is a planning aid, not an emergency alert authority. Follow current directions from local emergency management and confirm shelter availability before traveling.

## What the app covers

Six tabs — **Home**, **Prepare**, **Map**, **Updates**, **Power**, **Settings** — plus onboarding and screens for the kit, inventory, go-bags, medical needs, communication plan, drills, readiness summary, and plan transfer. English and Spanish, light and dark themes. See [`docs/FEATURES.md`](docs/FEATURES.md) for details.

## Documentation

| Read this | For |
|---|---|
| [`docs/FEATURES.md`](docs/FEATURES.md) | What each screen does |
| [`docs/maps-architecture.md`](docs/maps-architecture.md) | Map tab, offline packs, on-device routing, zone lookup |
| [`GLOSSARY.md`](GLOSSARY.md) | Domain terms — use these in issues, ADRs, and UI copy |
| [`docs/adr/`](docs/adr/) | Decisions already made, and why |
| [`docs/spec/`](docs/spec/README.md) | Compact release history (older build plans retired) |
| [`RELEASE_NOTES.md`](RELEASE_NOTES.md) | What shipped in 1.2.0 |
| [`AGENTS.md`](AGENTS.md) | Build, lint, and navigation rules for contributors and agents |

## Run and build

The Android-only Kotlin implementation is in [`native-android/`](native-android/README.md). From `native-android/`, build and install the Kotlin app with `./gradlew :app:installDebug`, run the unit tests with `./gradlew :app:testDebugUnitTest`, and build an APK with `./gradlew :app:assembleDebug`.

The Expo source remains in the repository as the feature and data migration reference while native parity is completed. Run it with `npm install` && `npm start`. MapLibre ships native code, so use an Android development build (`npm run android`) or an installed development client; Expo Go does not include the map module.

GitHub Actions build the native app: [`android-ci.yml`](.github/workflows/android-ci.yml) runs the Gradle unit tests and debug build on pushes and pull requests; [`android-release.yml`](.github/workflows/android-release.yml) builds a release APK on `v*` tags.

## Quality checks

For the native app:

```sh
cd native-android
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

For the Expo source:

```sh
npm run lint
npm run typecheck
```

Location, maps, notifications, QR scanning, and file import/export still need a manual pass on a physical device.

## Scope and data

- Offline map packs are capped at 3,000 tiles and 50 MB; offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- U.S. shelter data may come from FEMA; Mexico listings may rely on community-mapped data. Confirm a shelter is open with local authorities.
- Automated evacuation-zone lookup is available only in Florida; elsewhere use the zone published by your local authority.
- Location is requested only after you choose a location-based action. Plan data stays on the device unless you export or share it by QR code or `.stormready-plan` file, with no server involved.

Preparedness references: [FEMA](https://www.fema.gov/emergency-managers), [National Weather Service](https://www.weather.gov/), [Ready.gov](https://www.ready.gov/), [Mexico Protección Civil](https://www.gob.mx/proteccioncivil), [Mexico National Weather Service (SMN)](https://smn.conagua.gob.mx/es/), and [CENAPRED National Risk Atlas](https://www.atlasnacionalderiesgos.gob.mx/).
