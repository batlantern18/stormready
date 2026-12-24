# Map architecture

StormReady's Map tab renders a vector map and works offline: it saves one area's tiles, road graph, destination index, shelters, and (for Florida) evacuation context, then routes on-device. Address search and new downloads need a connection. Only the United States and Mexico are supported.

## Platform split

| | Native (iOS/Android) | Web |
|---|---|---|
| Renderer | MapLibre React Native (`@maplibre/maplibre-react-native`) | OpenStreetMap `<iframe>` |
| Offline | MapLibre offline pack + local road/search JSON | None (labeled online-only) |
| Routing | On-device A\* over the saved road graph | None |
| Search | `expo-location` geocoding + on-device destination index | Nominatim |

`src/app/(tabs)/map.native.tsx` is the full screen; `map.web.tsx` is the degraded fallback; `map.tsx` is the generic sibling Expo Router requires. MapLibre ships native code, so the map needs a development build, not Expo Go.

## Saved area ("area pack")

Saving a place downloads four artifacts in parallel and persists one combined record (`src/area.ts`, `src/storage/keys.ts`):

1. **Map tiles** — MapLibre offline pack (zoom 9–15), capped at **3,000 tiles / 50 MB**. Only one area is kept; a completed new pack deletes older ones.
2. **Road graph** — drivable OSM ways for a small core (~4 km radius) as a local JSON file.
3. **Destination index** — addresses and named places in the same core, as a local JSON file.
4. **Area intelligence** — nearby shelters and, for Florida, the evacuation zone and county evacuation PDF.

Large blobs live in files under `Paths.document`, not AsyncStorage. `src/storage/store.ts` handles versioned load/save with debounce and corruption quarantine. On startup the screen verifies referenced files exist and repairs broken records; a background effect warms the packed routing graph once the map has drawn.

Individual failures are best-effort and collected into one message, with road download failures first (roads are what offline routing depends on). A failed refresh of the same area preserves roads and the address index that already work.

## Offline road and address data (`src/offline-router.ts`)

- **Overpass mirrors:** a shared pool prefers the mirror that answered during the current download; `EXPO_PUBLIC_OVERPASS_MIRRORS` can override the public list.
- **Tiled downloads:** large boxes are split into 0.10° tiles, four in flight, with a 120 s deadline and `AbortSignal` cancellation. A timed-out or truncated tile is split into quarters rather than retried at the same size; partial results are kept and flagged.
- **Core vs. full roads:** area saves fetch core roads (motorway → residential). Trips outside the core download full roads (including service streets) for a corridor around the trip, merge them into the saved network, and persist the result so the trip works offline next time.
- **Tolerant parsing:** malformed Overpass ways are dropped or trimmed instead of aborting the download; coordinates are rounded to ~10 cm to keep files small. Caps: 30 MB road file, 20 MB destination index; road files over 40 MB are refused and reported.
- **Search:** `searchOfflineDestinations` strips accents, expands street abbreviations, requires every query term, and ranks exact/prefix matches (top 6 by default).

## On-device routing and guidance

Roads become a packed graph of typed arrays (`Float64Array` coordinates, `Int32Array` adjacency, `Float32Array` lengths, `Uint8Array` speeds), with a spatial grid for snapping. Only the packed graph stays in memory; parsed raw networks are discarded, and at most two graphs are cached. A graph with >2,000,000 edges is refused.

1. Stops snap to the nearest road **segment** (not an intersection node), up to 400 m; ramps are excluded.
2. If the destination's nearest road is unreachable, a reachability BFS snaps it to the closest reachable road.
3. A\* minimizes travel time using a strict lower-bound straight-line heuristic, respecting one-ways and speed limits, with a 700,000-visit guard.
4. Consecutive edges on the same road are grouped into turn-by-turn steps.

Guidance projects the GPS position onto the nearest route segment; exceeding **90 m** triggers off-route. Destination resolution tries saved shelters, then the offline index, then online geocoding (20 s timeout, US/MX only).

## Shelters, zones, and county maps

- **Shelters (`src/shelters.ts`):** FEMA National Shelter System within 50 km for US addresses; Overpass `emergency=shelter` / `amenity=shelter` within 50 km for Mexico. Stored in the area pack for offline use; sorted by haversine distance.
- **Florida evacuation zones (`src/zone.ts`):** point-in-polygon lookup against Florida DEM polygons, plus a WebView fallback to the state's official lookup tool. Manual entry is supported everywhere (`src/zone/verification.ts`); zones are stamped with provenance and flagged stale after **90 days**. A failed lookup never invents a zone.
- **County evacuation PDFs:** downloaded from Florida's official map server and opened locally.

## Networking and platform rules

`src/net/http.ts` provides `httpFetch` / `httpJson` with timeouts, backoff retries, an identifying `User-Agent`, and typed `HttpError`s. Response bodies are read as capped streams rather than buffered whole: Overpass sends chunked answers without `content-length`, and buffering them once caused native `OutOfMemoryError`s on Android.

- Location permission is requested **only after an explicit location action**, never at startup; a denial degrades to an inline message.
- Only use React Native's supported `accessibilityRole` values. `accessibilityRole="status"` crashes Android Fabric mounts; use `"text"` with `accessibilityLiveRegion="polite"`. (The Expo Jest suite was removed; the native app has Gradle unit tests in `native-android/app/src/test/`.)
- Web has no offline maps or routing; `map.tsx` re-exports `map.web.tsx`.

## Limits

One saved area at a time; no marker clustering; iOS configuration exists but is unverified; the map screen itself has no Jest mock. The pure routing, download, search, zone, and graph indexing logic is covered by the Gradle unit tests in `native-android/app/src/test/`.
