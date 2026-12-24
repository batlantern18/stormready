# StormReady Android

Native Android application written in Kotlin and Jetpack Compose. The Expo app at the repository root remains the feature and data behavior reference during the port.

## Run

```sh
./gradlew :app:installDebug
```

## Tests

Unit tests for the pure Kotlin logic run on the JVM:

```sh
./gradlew :app:testDebugUnitTest
```

They cover the power calculator, readiness summary, QR plan transfer, plan model defaults and serialization, zone provider registry, bilingual strings, and the offline road graph indexing helpers.

## Responsiveness choices

- Compose draws a small startup shell immediately while DataStore restores the plan asynchronously.
- Plan state stays in a `StateFlow`; updates are immutable and screen content reads the state it needs.
- Persistence writes are coalesced and delayed briefly so rapid taps do not queue disk writes on the UI thread.
- Long checklists and supply catalogs use `LazyColumn` with stable keys, so offscreen rows are not composed and status changes reuse row identity.
- The app has one Activity and switches lightweight tab content in place.
- The first usable frame is reported with `Activity.reportFullyDrawn()` and logged under `StormReadyStartup`, making startup cost visible in Android startup traces.

The implementation focuses on quick first paint, minimal main-thread work, stable list identity, and coalesced persistence writes. Builds include ARM 32-bit, ARM 64-bit, and 32-bit x86 ABIs; the x86_64 variant is excluded.

To capture a cold-start sample on a booted Android device, force-stop the app and start it with `adb shell am start -W -n com.stormready.android/.MainActivity`; the app also logs its first usable frame time with `adb logcat -s StormReadyStartup`.

## Port status

Implemented natively:

- First-run household setup, local plan storage, and the six main tabs.
- Preparation checklist and household size/supply-day settings.
- Emergency kit inventory with ownership, quantities, expiry dates, filters, and review timestamp.
- Personal, vehicle, work, kids, home, and custom go-bags with editable names and item packing state.
- Medical medications, powered devices, contacts, allergies, and care notes.
- Emergency contacts, meeting place, check-in routine, and backup contact details.
- Five offline preparedness drills with saved practice notes and suggested checklist follow-ups.
- A simplified readiness summary based on the data currently captured in the native app.
- Backup-power planner with multiple plans, custom/catalog devices, batteries and generators, runtime ranges, priority scenarios, surge checks, and outage tracking.
- Address-based shelter lookup using FEMA listings in the U.S. and community OpenStreetMap shelter data in Mexico, with external directions. Shelter availability must be verified with local authorities.
- Address-based U.S. NWS alert lookup with local offline snapshots; Mexico users get official source links.
- Current-location alert lookup after foreground location permission, with local alert snapshots.
- Florida evacuation-zone lookup from the official Florida ArcGIS layer; other locations use manually recorded zones.
- Trusted zone-provider guidance that identifies automated, community, and manual-only sources.
- Settings for light/dark appearance, weekly and monthly planning reminders, and medication refill reminders.
- Local Android-format JSON plan export/import through Android's system document picker (not yet compatible with the Expo transfer envelope). Medical and inventory fields are off by default; import previews basic plan counts and requires an explicit replace action. Saved plan clearing returns the app to setup.
- QR plan transfer using numbered frames and the Android format, with camera scanning and manual frame entry.
- Offline OpenFreeMap/MapLibre vector basemaps in light and dark styles, including saved streets, labels, and place details, plus OpenStreetMap road data and an offline address/place index. Routing uses on-device A* and foreground turn-by-turn progress with off-route detection. A route outside the saved area can use an online route or download a road corridor for later offline use. Saved map regions and road/destination files stay on the device and are excluded from plan transfer.

The supply recommendations are currently a small native catalog with household-size estimates; they do not yet reproduce the full Expo catalog and calculation rules. The readiness summary includes weighted factors, expiry status, age-aware zones, bands, reasons, and top gaps, but remains an adaptation because the native plan does not capture all Expo household personalization fields or verified-zone provenance. Many feature flows have English and Spanish copy, but the full app is not yet translated.

The Prepare, Map, and Updates toolbar icons use the MIT-licensed HeroIcons v1 Outline set via [svgicons.com](https://svgicons.com/icon-set/heroicons-outline-svg-icons): [clipboard-check](https://svgicons.com/icon/76822/clipboard-check), [location-marker](https://svgicons.com/icon/76945/location-marker), and [bell-alert](https://svgicons.com/icon/76773/bell-alert).

Remaining map limitations: only one saved area is managed at a time, and saved maps do not include live traffic or road closures. Automatic route progress requires a foreground GPS fix. Address geocoding and downloading new map areas need a connection; already saved tiles, destinations, and road routing work offline. The full locale/country-aware translation set and Expo-compatible transfer format remain to port.
