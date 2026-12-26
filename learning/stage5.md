# Stage 5 learning notes: Explore around your real location (with follow-up polish)

## What this stage does
- Explore now opens on **Near me**. It uses the phone's real latitude/longitude and searches
  inside a saved **5–30 km** radius in 5 km steps (**5, 10, 15, 20, 25 or 30 km**, default 10 km).
- A successful phone fix also detects the nearest supported city. **Settings only displays it**
  (disabled/greyed out); the old manual city dropdown is gone, so the app cannot save a city the
  user picked from a list as if it came from their location.
- The Explore city spinner is only a **browser**. Choosing Lahore shows places around Lahore
  city centre for that visit, but does not change the detected city for Home or Settings.
- Selecting **Near me** again clears the browsed city and uses the valid phone fix. If there is no
  fix, Explore falls back to the detected city centre or explains that location is needed.
- **Faster location feedback:** while a fresh fix is requested, the best last-known fix can arrive
  first as a preview. Explore updates the cached list and map at once, then replaces it with the
  final fix. Only the final fix changes the detected city or fetches from Overpass.
- The map **glides** to the fix (or browsed city) instead of jumping, shows a user marker, an
  optional GPS accuracy circle and straight guide lines to the shown pins. Lines are not road
  routes. The note on the map says this. The location and map controls squeeze and spring back
  with a light haptic tap, so every press is visible.
- **Search is local to the loaded area.** The search box filters the places already loaded for the
  active radius and city; it is not a global Overpass search. Its hint and empty-state messages
  say so, mention the radius and area, and point to Browse city when the typed text is another
  city name. Typing is debounced, and map pins/lines are redrawn only when the map is visible.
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
| Radius rules | `util/PlaceArea.MIN_RADIUS_KM / DEFAULT_RADIUS_KM / MAX_RADIUS_KM`, `normalizeRadiusKm`, `clampRadiusKm`, `AppPrefs.getRadiusKm/setRadiusKm`, `ExploreFragment.setupSpinners` | The UI allows six choices from 5 to 30 km in 5 km steps (default 10 km). `normalizeRadiusKm` rejects anything else; `clampRadiusKm` protects Overpass from a huge radius requested by other code. The choice is saved in SharedPreferences for the next visit. |
| Instant preview, then fresh fix | `LocationHelper.Callback.onLocationPreview`, `LocationHelper.requestSingle`, `chooseProvider`, `ExploreFragment.onDeviceLocationPreview`, `onDeviceLocationFound` | A fresh location request can take seconds. The best last-known fix is delivered as an optional preview so cached places appear at once. Network provider is tried before GPS for a quicker answer; 6 seconds is the wait limit before the fallback. A preview does not save the detected city or start Overpass; the final fix does that. |
| Gliding map and press feedback | `ExploreFragment.centerMapOnOrigin`, `MAP_ANIM_MS`, `addPressBounce`, `pulseButton`, `springBack`, `OvershootInterpolator` | `animateTo(target, zoom, 650)` moves the map smoothly so the user can follow the change. On touch down a control shrinks and becomes slightly transparent; on release it springs back with overshoot and a haptic tap. The touch listener returns `false`, so the normal click still runs. The toolbar location action pulses the on-screen control too. |
| Debounced local search and lazy map redraw | `ExploreFragment.setupToolbarMenu`, `searchLoadRunnable`, `SEARCH_DEBOUNCE_MS`, `displayedPlaces`, `mapOverlaysDirty`, `updateViewMode`, `load`, `strings.xml` | Typing waits 160 ms after the last key before filtering, so quick typing does not rebuild the list on every letter. Map overlays are only redrawn when the map is actually showing. Search only filters the active radius/city pool; the hint and empty-state strings explain that limit instead of pretending it searches the whole world. |
| Pinned versus unpinned places | `PlaceArea.isWithinRadius`, `filterByRadius`, `filterForCityBrowse`, `ExploreFragment.load`, `PlaceDialog` | Distance needs coordinates. Pinned places are filtered by real distance from the origin. Unpinned user rows have no coordinates to measure, so they belong to city browsing by saved city/address instead. A warning tells the user why their new place may not show in Near me yet. |
| Cache key | `util/SyncPolicy.exploreCacheKey`, `shouldRefreshOsm`, `AppPrefs.getOsmSyncKey/setOsmSync`, `ExploreFragment.refreshPlaces` | Overpass is a shared free service, so the app should not ask on every screen opening. The cache remembers the browsed city or GPS point plus radius. GPS coordinates round to 3 decimal places (about 110 m) so tiny GPS jitter does not cause a new network request. A new city, radius, movement or 24-hour age triggers a fetch. |
| Map overlays | `ExploreFragment.updateMapMarkers`, `Polygon.pointsAsCircle`, `Polyline`, `zoomForRadiusKm`, `centerMapOnOrigin` | The accuracy circle shows GPS uncertainty in metres. The lines are crow-flies guides from the user marker to each shown pinned place. Old dynamic overlays are removed first so refreshes do not leave duplicate pins or lines. The map can appear even with zero places so the locate button can show the user marker. |
| Lifecycle and saved state | `ExploreFragment.onSaveInstanceState`, `onCreateView`, `onResume`, `updateViewMode` | Rotation can destroy the screen. Keeping the browsed city, device fix, accuracy, radius, filters, tab and selected card means the user returns to the same state. Notices about location problems are remembered while a network refresh runs. |
| Read-only settings and honest fallbacks | `SettingsActivity`, `HomeFragment`, `PlacesFragment`, `EmergencyActivity` | A disabled spinner plus helper text makes it clear the city is automatic. Home shows "City not detected" instead of a fake default. The directory shows a message when there is no detected city. Emergency falls back to the detected city centre or explains there is none. |

## How the data flows
1. Location permission is granted and `LocationHelper.requestSingle` starts. It picks the
   network provider first (GPS if network is off) and, if a last-known fix exists, calls
   `onLocationPreview` immediately. `ExploreFragment.onDeviceLocationPreview` validates it,
   updates the fix/accuracy and calls `load()` using cached rows. The map glides to the preview.
2. The fresh fix (or the last-known/timeout fallback) arrives at `onLocation`. Explore validates
   it, saves the accuracy, calls `prefs.detectCityFromLocation(lat, lng)`, resolves the origin,
   `load()`s the cached rows and calls `refreshPlaces(false)` to ask Overpass if needed.
3. `ExploreFragment.load()` reads every cached OSM/user row from `DBHelper.getExplorePlaces()`.
   - Near me: `PlaceArea.filterByRadius` keeps pinned rows inside the radius.
   - City browse/fallback: `PlaceArea.filterForCityBrowse` keeps pinned rows inside the radius
     around that city centre and also unpinned user rows that belong to that city.
   - Then `PlaceFilter.apply` applies the search text, category, 24-hour filter and sort.
   - `displayedPlaces` stores the result and `mapOverlaysDirty` marks the map for a redraw.
4. `ExploreFragment.refreshPlaces()` builds a cache key and calls Overpass only when needed.
   Results are mapped and cached in SQLite with the active city label. Offline use still reads
   the cached rows through the same filtering.
5. `updateViewMode()` shows list, map, or empty state. If the map is visible and
   `mapOverlaysDirty` is true, it calls `updateMapMarkers()` to draw the accuracy circle, guide
   lines, place markers and user marker, then clears the dirty flag. `centerMapOnOrigin()` glides
   to the origin at a zoom related to the chosen radius.
6. Typing in search updates `query` at once but posts `searchLoadRunnable` with a 160 ms delay.
   Submitting or leaving the screen cancels the pending runnable. Sorting, changing radius or
   choosing a city also call `load()`, which uses the latest `query`.

## Tests and what they cover
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Stage 4 ended with 77 local tests. Stage 5 has **83 tests in 13 suites, 0 failures**:
  - `OverpassQueryTest` checks coordinate queries and the 5–30 km radius clamp.
  - `CityCoordsTest` adds nearest-city detection and invalid-fix cases.
  - `PlaceAreaTest` adds all six radius choices (5 to 30), distance filtering and city-browse rules.
  - `SyncPolicyTest` adds GPS/city/radius cache keys and cache refresh rules.
- These are local JUnit tests only. Phone location permission, actual GPS/network fixes, preview
  timing, map animations, press bounce/haptics, debounced typing, accessibility, rotation and
  light/dark appearance still need testing on a real phone.

## Three small exercises (simple English)
1. **Karachi detection test.** Add a test in `CityCoordsTest` that calls
   `CityCoords.nearest(24.8607, 67.0011)` and checks the name is `"Karachi"`. Also check that
   `detectCity(0, 0)` is null. Read the loop in `CityCoords.nearest` and explain why it compares
   all 20 cities instead of stopping at the first one.
2. **Radius limits and preview order.** In `PlaceAreaTest`, add checks that
   `normalizeRadiusKm(25)` is 25, `normalizeRadiusKm(35)` is 10 (rejected, so default), and
   `clampRadiusKm(99)` is 30. Then read `LocationHelper.requestSingle` and
   `ExploreFragment.onDeviceLocationPreview`. Explain in two sentences why the preview may update
   the map/list but must not call `prefs.detectCityFromLocation` or `refreshPlaces`.
3. **Tune glide and typing delay.** Change `MAP_ANIM_MS` from `650L` to `1500L` and
   `SEARCH_DEBOUNCE_MS` from `160L` to `500L`, then run the app on a phone and describe how the
   map and search feel. Explain why `onQueryTextChange` calls `removeCallbacks` before
   `postDelayed`, and why `updateViewMode` checks `showMap && mapOverlaysDirty` before redrawing
   pins. Remember to put the two constants back after the experiment.
