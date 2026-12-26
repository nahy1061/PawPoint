# Stage 5 learning notes: Explore around your real location

## What this stage does
- Explore now opens on **Near me**. It uses the phone's real latitude/longitude and searches
  inside a saved **5, 10 or 15 km** radius (default 10 km).
- A successful phone fix also detects the nearest supported city. **Settings only displays it**
  (disabled/greyed out); the old manual city dropdown is gone, so the app cannot save a city the
  user picked from a list as if it came from their location.
- The Explore city spinner is only a **browser**. Choosing Lahore shows places around Lahore
  city centre for that visit, but does not change the detected city for Home or Settings.
- Selecting **Near me** again clears the browsed city and uses the valid phone fix. If there is no
  fix, Explore falls back to the detected city centre or explains that location is needed.
- The map centres on the fix, shows a user marker, an optional GPS accuracy circle and straight
  guide lines to the shown pins. Lines are not road routes. The note on the map says this.
- A place saved **without a map pin** cannot be measured against the phone radius. It stays out of
  Near me, can appear in city browsing through its saved city/address, and the save message tells
  the user to add a pin to show it in Near me.
- The place map picker starts at the existing pin, a valid last-known fix (when permission is
  already granted), the detected city centre, or Pakistan/country zoom if none is known.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| Nearest supported city | `util/CityCoords.nearest`, `detectCity`, `AppPrefs.detectCityFromLocation`, `ExploreFragment.onDeviceLocationFound`, `EmergencyActivity` | GPS returns numbers, not a city name. The app compares the fix with 20 built-in city centres using `GeoUtils.distanceKm` and saves the closest name. Invalid fixes and `(0,0)` return null. Only a location fix changes the detected city. |
| Actual fix as search origin | `ExploreFragment.resolveOrigin`, `OverpassQuery.buildAround`, `OverpassRepository.fetchAndCache` | "Near me" must mean the user's position, not a city centre. `buildAround` writes `(around:meters,lat,lng)` into the Overpass query. City browsing replaces the origin with that city's centre on purpose. |
| Radius rules | `util/PlaceArea.MIN_RADIUS_KM / DEFAULT_RADIUS_KM / MAX_RADIUS_KM`, `normalizeRadiusKm`, `clampRadiusKm`, `AppPrefs.getRadiusKm/setRadiusKm`, `ExploreFragment.setupSpinners` | The UI allows only three radio-style choices. `clampRadiusKm` protects Overpass from a huge radius requested by other code. The choice is saved in SharedPreferences for the next visit. |
| Pinned versus unpinned places | `PlaceArea.isWithinRadius`, `filterByRadius`, `filterForCityBrowse`, `ExploreFragment.load`, `PlaceDialog` | Distance needs coordinates. Pinned places are filtered by real distance from the origin. Unpinned user rows have no coordinates to measure, so they belong to city browsing by saved city/address instead. A warning tells the user why their new place may not show in Near me yet. |
| Cache key | `util/SyncPolicy.exploreCacheKey`, `shouldRefreshOsm`, `AppPrefs.getOsmSyncKey/setOsmSync`, `ExploreFragment.refreshPlaces` | Overpass is a shared free service, so the app should not ask on every screen opening. The cache remembers the browsed city or GPS point plus radius. GPS coordinates round to 3 decimal places (about 110 m) so tiny GPS jitter does not cause a new network request. A new city, radius, movement or 24-hour age triggers a fetch. |
| Map overlays | `ExploreFragment.updateMapMarkers`, `Polygon.pointsAsCircle`, `Polyline`, `zoomForRadiusKm`, `centerMapOnOrigin` | The accuracy circle shows GPS uncertainty in metres. The lines are crow-flies guides from the user marker to each shown pinned place. Old dynamic overlays are removed first so refreshes do not leave duplicate pins or lines. The map can appear even with zero places so the locate button can show the user marker. |
| Lifecycle and saved state | `ExploreFragment.onSaveInstanceState`, `onCreateView`, `onResume`, `updateViewMode` | Rotation can destroy the screen. Keeping the browsed city, device fix, accuracy, radius, filters, tab and selected card means the user returns to the same state. Notices about location problems are remembered while a network refresh runs. |
| Read-only settings and honest fallbacks | `SettingsActivity`, `HomeFragment`, `PlacesFragment`, `EmergencyActivity` | A disabled spinner plus helper text makes it clear the city is automatic. Home shows "City not detected" instead of a fake default. The directory shows a message when there is no detected city. Emergency falls back to the detected city centre or explains there is none. |

## How the data flows
1. Location permission is granted and `LocationHelper.requestSingle` returns
   `(lat, lng, accuracyMeters)`.
2. `ExploreFragment` validates the fix, saves the accuracy, calls
   `prefs.detectCityFromLocation(lat, lng)` and updates the origin.
3. `ExploreFragment.load()` reads every cached OSM/user row from `DBHelper.getExplorePlaces()`.
   - Near me: `PlaceArea.filterByRadius` keeps pinned rows inside the radius.
   - City browse/fallback: `PlaceArea.filterForCityBrowse` keeps pinned rows inside the radius
     around that city centre and also unpinned user rows that belong to that city.
   - Then `PlaceFilter.apply` applies the search text, category, 24-hour filter and sort.
4. `ExploreFragment.refreshPlaces()` builds a cache key and calls Overpass only when needed.
   Results are mapped and cached in SQLite with the active city label. Offline use still reads
   the cached rows through the same filtering.
5. `updateMapMarkers()` draws the accuracy circle and guide lines, then place markers, then the
   user marker. `updateViewMode()` shows list, map, or empty state and centres the map at a zoom
   related to the chosen radius.

## Tests and what they cover
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Stage 4 ended with 77 local tests. Stage 5 has **83 tests in 13 suites, 0 failures**:
  - `OverpassQueryTest` checks coordinate queries and radius clamping.
  - `CityCoordsTest` adds nearest-city detection and invalid-fix cases.
  - `PlaceAreaTest` adds radius choices, distance filtering and city-browse rules.
  - `SyncPolicyTest` adds GPS/city/radius cache keys and cache refresh rules.
- These are local JUnit tests only. Phone location permission, actual GPS fixes, map drawing,
  accessibility, rotation and light/dark appearance still need testing on a real phone.

## Three small exercises (simple English)
1. **Karachi detection test.** Add a test in `CityCoordsTest` that calls
   `CityCoords.nearest(24.8607, 67.0011)` and checks the name is `"Karachi"`. Also check that
   `detectCity(0, 0)` is null. Read the loop in `CityCoords.nearest` and explain why it compares
   all 20 cities instead of stopping at the first one.
2. **Change GPS precision.** In `SyncPolicy.exploreCacheKey`, change `%.3f` to `%.4f` and update
   the expected GPS key in `SyncPolicyTest`, then run the tests. Explain in two sentences why more
   decimal places make the app fetch more often when the phone moves.
3. **Pinned versus unpinned.** Add a `PlaceAreaTest` with three places: a pinned place about 1 km
   from Rawalpindi centre, a pinned Lahore place, and an unpinned place saved in Rawalpindi.
   Check that `filterByRadius` returns only the 1 km pinned place, while `filterForCityBrowse`
   returns the 1 km pinned place and the unpinned Rawalpindi place. Explain why the unpinned row
   cannot be checked against the phone's radius.
