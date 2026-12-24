# StormReady

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household build an emergency plan, keep supplies current, coordinate with one another, and check official local guidance. Plan data stays on the device; there is no account, and no server stores it.

The app is written in Kotlin and Jetpack Compose for Android. The Gradle project is at the repository root.

StormReady is a planning aid, not an emergency alert authority. Follow current directions from local emergency management and confirm shelter availability before traveling.

## What the app covers

Five main tabs — **Home**, **Prepare**, **Map**, **Updates**, **Power** — plus onboarding, Settings from the top right of Home, and screens for the kit, inventory, go-bags, medical needs, communication plan, drills, readiness summary, and plan transfer. English and Spanish, light and dark themes. See [`docs/FEATURES.md`](docs/FEATURES.md) for details.

Onboarding has five steps: language, household, home location, evacuation zone, and ready summary. The saved home location is shared by Home, zone lookup, alerts, shelters, and maps. Home prompts for it when the location step is skipped.

## Documentation

| Read this | For |
|---|---|
| [`docs/FEATURES.md`](docs/FEATURES.md) | What each screen does |
| [`docs/maps-architecture.md`](docs/maps-architecture.md) | Map tab, offline packs, on-device routing, zone lookup |
| [`GLOSSARY.md`](GLOSSARY.md) | Domain terms — use these in issues, ADRs, and UI copy |
| [`docs/adr/`](docs/adr/) | Decisions already made, and why |
| [`docs/spec/`](docs/spec/README.md) | Compact release history (older build plans retired) |
| [`RELEASE_NOTES.md`](RELEASE_NOTES.md) | Release highlights |
| [`AGENTS.md`](AGENTS.md) | Build, test, and code rules for contributors and agents |

## Run and build

From the repository root:

```sh
./gradlew :app:installDebug       # install on a connected device or emulator
./gradlew :app:testDebugUnitTest  # pure Kotlin unit tests (JVM)
./gradlew :app:assembleDebug      # debug APK
./gradlew :app:assembleRelease    # release APK
```

GitHub Actions build the app: [`android-ci.yml`](.github/workflows/android-ci.yml) runs the Gradle unit tests and debug build on pushes and pull requests; [`android-release.yml`](.github/workflows/android-release.yml) builds a release APK on `v*` tags.

## Quality checks

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Location, maps, notifications, QR scanning, and file import/export still need a manual pass on a physical device.

## Scope and data

- Offline map packs are capped at 3,000 tiles and 50 MB per style; offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- U.S. shelter data may come from FEMA; Mexico listings may rely on community-mapped data. Confirm a shelter is open with local authorities.
- Automated evacuation-zone lookup is available only in Florida; elsewhere use the zone published by your local authority.
- Location is requested only after you choose a location-based action. Plan data stays on the device unless you export or share it by QR code or `.stormready-plan` file, with no server involved.

Preparedness references: [FEMA](https://www.fema.gov/emergency-managers), [National Weather Service](https://www.weather.gov/), [Ready.gov](https://www.ready.gov/), [Mexico Protección Civil](https://www.gob.mx/proteccioncivil), [Mexico National Weather Service (SMN)](https://smn.conagua.gob.mx/es/), and [CENAPRED National Risk Atlas](https://www.atlasnacionalderiesgos.gob.mx/).

## Implementation notes

- Compose draws a small startup shell immediately while DataStore restores the plan asynchronously.
- Plan state stays in a `StateFlow`; updates are immutable and screen content reads the state it needs.
- Persistence writes are coalesced and delayed briefly so rapid taps do not queue disk writes on the UI thread.
- Long checklists and supply catalogs use `LazyColumn` with stable keys, so offscreen rows are not composed and status changes reuse row identity.
- The app has one Activity and switches lightweight tab content in place.
- The first usable frame is reported with `Activity.reportFullyDrawn()` and logged under `StormReadyStartup`, making startup cost visible in Android startup traces.

To capture a cold-start sample on a booted Android device, force-stop the app and start it with `adb shell am start -W -n com.stormready.android/.MainActivity`; the app also logs its first usable frame time with `adb logcat -s StormReadyStartup`.

## Feature status

Implemented natively:

- Five-step onboarding: language, household details (people, infants, supply days, county/state, pets, vehicle, medical and accessibility needs), shared home location, manual evacuation zone with validation and official source links, and a ready summary with kit water estimate, zone status, and checklist progress.
- Home location prompt and editor on Home when skipped, plus shared address and coordinates for alerts, zone checks, shelters, and maps.
- Preparation checklist and household size/supply-day settings.
- Emergency kit inventory with ownership, quantities, expiry dates, filters, and review timestamp.
- Personal, vehicle, work, kids, home, and custom go-bags with editable names and item packing state.
- Medical medications, powered devices, contacts, allergies, and care notes.
- Emergency contacts, meeting place, check-in routine, and backup contact details.
- Five offline preparedness drills with saved practice notes and suggested checklist follow-ups.
- A simplified readiness summary based on the data currently captured in the native app.
- Backup-power planner with multiple plans, custom/catalog devices, batteries and generators, runtime ranges, priority scenarios, surge checks, and outage tracking.
- Address-based shelter lookup using FEMA listings in the U.S. and community OpenStreetMap shelter data in Mexico, with external directions.
- Address-based U.S. NWS alert lookup with local offline snapshots; Mexico users get official source links.
- Current-location alert lookup after foreground location permission, with local alert snapshots.
- Florida evacuation-zone lookup from the official Florida ArcGIS layer; other locations use manually recorded zones.
- Trusted zone-provider guidance that identifies automated, community, and manual-only sources.
- Settings for light/dark appearance, language, weekly and monthly planning reminders, medication refill reminders, plan export/import, and QR transfer.
- Offline OpenFreeMap/MapLibre vector basemaps in light and dark styles, including saved streets, labels, and place details, plus OpenStreetMap road data and an offline address/place index. Routing uses on-device A* and foreground turn-by-turn progress with off-route detection.

The supply recommendations are currently a small native catalog with household-size estimates. Many feature flows have English and Spanish copy, but the full app is not yet translated.

The Prepare, Map, and Updates toolbar icons use the MIT-licensed HeroIcons v1 Outline set via [svgicons.com](https://svgicons.com/icon-set/heroicons-outline-svg-icons): [clipboard-check](https://svgicons.com/icon/76822/clipboard-check), [location-marker](https://svgicons.com/icon/76945/location-marker), and [bell-alert](https://svgicons.com/icon/76773/bell-alert). The Settings and Home icons use the Material icon set.

Remaining map limitations: only one saved area is managed at a time, and saved maps do not include live traffic or road closures. Automatic route progress requires a foreground GPS fix. Address geocoding and downloading new map areas need a connection; already saved tiles, destinations, and road routing work offline.
