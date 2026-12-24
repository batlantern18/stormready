# Map architecture

StormReady's Map tab renders a vector map in Jetpack Compose and works offline: it saves one area's tiles, road graph, destination index, shelters, and (for Florida) evacuation context, then routes on-device. Address search and new downloads need a connection. Only the United States and Mexico are supported.

## Implementation

- `app/src/main/java/com/stormready/android/ui/OfflineMapScreen.kt` is the Map screen. It starts at the saved home location and prefills the area query from the home address.
- `OfflineBasemap.kt` draws the MapLibre vector basemap with offline tile sources.
- `app/src/main/java/com/stormready/android/data/offline/OfflineTileRepository.kt` stores saved map tiles.
- `OfflineDownload.kt` downloads tiles, roads, and destinations for an area.
- `OfflineGraph.kt` builds and searches the packed road graph used for routing.
- `OfflineDestinations.kt` stores the offline address and place index.
- `OfflineHttp.kt` and `NetworkHelpers.kt` handle HTTP timeouts, retries, and capped response streams.

## Saved area ("area pack")

Saving a place downloads map tiles, roads, the destination index, and area intelligence. Only one area is kept; a completed new pack replaces older ones.

- **Map tiles** — OpenFreeMap/MapLibre vector tiles in light and dark styles, capped at **3,000 tiles / 50 MB** per style.
- **Road graph** — drivable OpenStreetMap ways for a core around the saved place, stored as a local file.
- **Destination index** — addresses and named places in the same core, stored as a local file.
- **Area intelligence** — nearby shelters and, for Florida, evacuation-zone context.

Saved files stay on the device and are excluded from plan transfer. A failed refresh of the same area preserves roads and the address index that already work.

## On-device routing and guidance

Roads become a packed graph with spatial indexing for snapping. Routing uses on-device A* with a travel-time cost, one-way and speed-limit handling, and turn-by-turn step grouping.

Guidance projects the GPS position onto the nearest route segment. Moving more than **90 m** from the route triggers off-route detection. Routes outside the saved area can use an online route or download a road corridor for later offline use. Address geocoding uses Nominatim and needs a connection.

## Shelters, zones, and county maps

- **Shelters (`ShelterRepository.kt`):** FEMA National Shelter System within 50 km for U.S. addresses; Overpass `emergency=shelter` / `amenity=shelter` within 50 km for Mexico. Sorted by distance.
- **Florida evacuation zones (`FloridaZoneRepository.kt`):** lookup against the official Florida ArcGIS layer. Other locations use a manually entered zone. A failed lookup never invents a zone.
- **Zone guidance (`ZoneGuidance.kt`):** uses saved home coordinates as a fallback and prefills the shelter search from the home address.
- **County evacuation PDFs:** opened from official Florida sources.

## Networking and privacy

- Location permission is requested **only after an explicit location action**, never at startup; a denial degrades to an inline message.
- Address geocoding and new downloads need a connection; saved tiles, destinations, and road routing work offline.
- Home location is stored only on the device with the rest of the plan.

## Limits

One saved area at a time; no marker clustering. Saved maps do not include live traffic or road closures. Automatic route progress requires a foreground GPS fix. The pure routing and graph indexing logic is covered by Gradle unit tests in `app/src/test/`.
