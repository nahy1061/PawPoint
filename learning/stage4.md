# Stage 4 learning notes: Map, location, bottom card, Emergency and WebView

## What this stage does
- **Explore** now has a **Map / List** switch. The map uses **osmdroid 6.1.18** with free
  OpenStreetMap tiles and coloured place pins. A user-location pin appears when the phone gives
  a location. The OpenStreetMap credit link stays visible on the list footer and on the map.
- Tapping a place pin opens a **bottom card** with name, address, distance, category, optional
  24-hour/source tags, Favourite, Call, WhatsApp and Directions. Missing Call/WhatsApp buttons
  stay hidden. Tapping the card opens full details; closing the card or tapping empty map space
  hides it.
- **Location is optional.** After login the app asks once for location. If permission is already
  granted but the phone's location switch is off, it explains why and offers **Open settings**.
  A denial, switched-off location or failed fix keeps the chosen city working. The locate buttons
  in Explore, Emergency and the pin picker ask again when the user taps them.
- Add/Edit place has an optional **Pick on map** pin picker. It saves the map-centre latitude and
  longitude; no pin is stored as `0,0`.
- **Emergency** lists vets near the current origin (phone location or chosen city centre), sorted
  **24-hour first, then nearest**. Vets without coordinates or far from the origin are not shown.
- **City and empty-state follow-up:** Settings chooses a city from a fixed list, places from other
  cities (for example Lahore vets under Rawalpindi) are filtered out, and an empty Explore result
  hides the map/list instead of drawing the map under the empty card.
- A reusable **WebViewActivity** opens the OpenStreetMap copyright page from Explore and About.
  It has loading, error/retry, safe URL handling and proper back/lifecycle behaviour.
- All controls still follow the green family from Stage 3. Map pins use the documented colours:
  vets teal + cross, shelters navy + house, shops peach + bag.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| Map widget and tiles | `ExploreFragment.setupMap`, `dialog_map_picker.xml`, `PawPointApp.initOsmdroid`, `util/OsmTileSource` | `MapView` draws slippy map tiles. osmdroid needs a tile source, zoom limits, touch controls and a cache. `OsmTileSource` uses OpenStreetMap's standard free tile URL without osmdroid's user-agent normalisation. |
| User-Agent and tile cache | `PawPointApp.initOsmdroid`, `OverpassQuery.USER_AGENT`, `OsmTileSource` | Free OSM services expect the app to identify itself and avoid downloading the whole world. Tiles are cached in app-specific storage, so no storage permission is needed. The tile source must actually send PawPoint's UA, not osmdroid's normalised package id. |
| Map overlays | `ExploreFragment.updateMapMarkers`, `buildPlaceMarker`, `buildUserMarker` | Markers are overlays drawn above the tiles. Removing old overlays before adding new ones prevents duplicate pins after search, sort, refresh or rotation. |
| Drawable bounds and density | `ExploreFragment.dp`, `Marker.setBounds`, `Marker.setAnchor` | A marker icon is a `Drawable`; it needs pixel bounds and an anchor point. `dp()` converts design sizes to the phone's density. `mutate()` keeps the icon state separate. |
| Map event order | `ExploreFragment.setupMap` (`MapEventsOverlay` added before markers) | Empty-map taps and marker taps arrive through the same map. Adding the background tap receiver first lets a marker tap still show its card, while an empty tap closes the card. Returning `false` from the map event keeps pan/zoom working. |
| Permission request launcher | `ExploreFragment.locationPermissionLauncher`, `EmergencyActivity.locationPermissionLauncher` | `registerForActivityResult` handles the runtime permission dialog safely. The app checks the result and only starts a location request when permission is actually granted. |
| Single location and fallback | `util/LocationHelper` | A map should not block forever waiting for GPS. The helper asks for one fix, times out after 12 seconds, keeps one best last-known location and delivers exactly one callback. |
| Old/new Android location APIs | `LocationHelper.SingleRequest.start` | Android 11+ has `getCurrentLocation`; older versions use `requestSingleUpdate`. Supporting both keeps minSdk 24 while using the newer API on newer phones. |
| Approximate location | `LocationHelper.chooseProvider`, `bestLastKnown` | Android 12 can grant only approximate (coarse) location. GPS needs fine permission; the network provider works for coarse-only. Exceptions are caught so the app falls back instead of crashing. |
| State saving | `ExploreFragment.onSaveInstanceState`, `EmergencyActivity.onSaveInstanceState`, `WebViewActivity.onSaveInstanceState` | Rotation destroys and recreates screens. Saving mode, filters, selected pin, device origin and WebView state keeps the user in the same place. |
| Pure ordering logic | `util/EmergencyOrder` | Sorting rules are plain Java with no Android classes, so JUnit can test 24-hour priority, distance, missing pins, ties and phone selection quickly. |
| SQLite filter change | `DBHelper.getPlaces` (`FILTER_EMERGENCY`), `PlacesFragment.load`, `EmergencyActivity.callTopVet` | Emergency fetches vets, then `PlaceArea.filterNear` keeps only those near the origin; `EmergencyOrder` does the visible 24-hour and distance ordering. |
| Fixed city list | `CityCoords.supportedCities`, `CityCoords.normalize`, `SettingsActivity` (`spinner_city`), `AppPrefs.getCity/setCity` | A `Spinner` can only return list items, so typos and gibberish cannot be saved. Normalising also fixes old lower-case values and falls back to Rawalpindi for bad saved text. |
| City scoping | `util/PlaceArea.belongsToCity/filterForCity`, `DBHelper.getExplorePlaces`, `PlacesFragment.load` | A place belongs to a city by OSM cache city, user pin distance (25 km), saved city or address. This hides far-away user places such as Lahore vets under Rawalpindi while keeping the Rawalpindi/Islamabad overlap. |
| Near filter | `PlaceArea.isNear/filterNear`, `PlacesFragment`, `EmergencyActivity` | Vets without a pin or farther than 25 km from the origin do not belong in a nearby Emergency list. |
| One-time prompt | `MainActivity.promptForLocationOnce`, `AppPrefs.isLocationPromptDone/setLocationPromptDone` | A boolean stops the permission dialog nagging on every launch. Rotation (`savedInstanceState == null`) does not trigger it again. |
| Location switch check | `LocationHelper.isLocationEnabled`, `MainActivity` permission callback, `ExploreFragment.locateMe`, `EmergencyActivity.locateMe` | Permission and the phone's location switch are two different things. Checking both lets the app guide the user to `Settings.ACTION_LOCATION_SOURCE_SETTINGS` and avoid stale cached fixes when location is off. |
| Settings dialog helper | `UiUtils.showLocationSettingsDialog` | Shared dialog code called from MainActivity, Explore and Emergency has one message and one action: open phone location settings or choose Not now. |
| Empty-content visibility | `ExploreFragment.updateViewMode`, `emptyResults` | Empty state is a sibling of the map/list containers in a `FrameLayout`. Hiding both containers when `emptyResults` is true means only the empty card is visible, and `mapView.onPause()` stops hidden map work. |
| Map picker dialog | `PlaceDialog.openMapPicker`, `pickerCenter` | A dialog can hold its own `MapView`. The centre point plus the fixed pin is the chosen coordinate. `onResume`/`onPause`/`onDetach` follow the dialog's life. |
| WebView routing | `util/WebAddress`, `WebViewActivity.openOutsideOrBlock` | Web content must stay within a small, safe set of URL schemes. Only `http`/`https` loads inside; phone/mail/map links open other apps; everything else is blocked. |
| WebView client callbacks | `WebViewActivity` (`WebChromeClient`, `WebViewClient`) | One callback updates the progress bar; another handles main-frame load errors; another decides what happens when a link is tapped. |
| WebView lifecycle | `WebViewActivity.onResume/onPause/onSaveInstanceState/onDestroy` | WebView holds a lot of memory and timers. Pausing, saving state, stopping loads and destroying it prevents leaks and preserves the page across rotation. |

## How location flows (and why it can fail safely)
1. The manifest declares coarse and fine location. Declaring permission does **not** show a
   dialog by itself.
2. On first opening MainActivity after login, `promptForLocationOnce()` runs once from a posted
   callback. If permission is not granted, `locationPermissionLauncher` shows the Android dialog.
   If permission was already granted but `LocationHelper.isLocationEnabled()` is false,
   `UiUtils.showLocationSettingsDialog()` offers the phone's location settings screen.
3. On Explore, tapping the locate button or menu item calls `locateMe()`. If permission is not
   granted, its `locationPermissionLauncher` shows the Android dialog. If permission is granted
   but location is switched off, it shows the settings dialog and falls back to the city. Otherwise
   it calls `requestDeviceLocation()`.
4. On Explore `onResume()`, the app tries one automatic fresh fix only when permission is
   already granted, phone location is on, and it has not tried yet in this screen instance.
   Otherwise the chosen city origin is used.
5. `LocationHelper.requestSingle()` checks permission and the location switch again, then picks
   GPS when fine permission is granted and GPS is enabled, otherwise the network provider. If no
   provider is usable it calls `onUnavailable()` immediately instead of returning a stale
   last-known location from another city.
6. On Android 11+ it calls `LocationManager.getCurrentLocation(provider, cancelSignal, ...)`. On
   older versions it registers a `LocationListener` with `requestSingleUpdate`.
7. A `Handler` posts a 12-second timeout. Whichever happens first (fresh fix, provider disabled,
   old-last-known fallback, error or timeout) marks the request done. Later callbacks are ignored.
8. `ExploreFragment` receives the fix on the main thread, stores `usingDeviceLocation`,
   `deviceLat` and `deviceLng`, updates the adapter origin, reloads the list, moves the map and
   shows "Near you". If location fails, `onLocationFailed()` restores the city origin and shows
   a banner. Emergency uses the same idea with its own origin label.
9. Why store the last device location in saved state? After rotation the screen can keep using
   the same origin without asking for another fix immediately.

## How the map, markers and bottom card work
- `ExploreFragment.onViewCreated` creates the list adapter and sets up the map. `mapMode` chooses
  whether `listContainer` or `mapContainer` is visible. `updateViewMode()` also updates the
  toggle button label/icon and pauses/resumes the map.
- Both the Explore map and the pin picker use `OsmTileSource.get()`, which wraps the official
  `https://tile.openstreetmap.org/` URL with OSM's limits: at most 2 concurrent downloads, no bulk
  downloads and no preventive off-screen downloads. The maps also use `setTilesScaledToDpi(true)`
  so tiles look sharp on high-density screens, zoom limits 5–19 and multi-touch controls.
- `updateMapMarkers(places)` removes old dynamic markers, adds one marker for each loaded place
  that `hasCoordinates()`, adds a user marker if a device origin exists, then invalidates the map.
- Each place marker stores the `Place` with `marker.setRelatedObject(p)`. When tapped, the click
  listener reads that object and calls `showMapCard(p)`. This avoids re-searching the list just
  to know which place a pin represents.
- `bindMapCard` fills the card text and reuses `PlaceBadges` for the same tag colours as the list.
  It shows Call only if `GeoUtils.hasPhone(p)` and WhatsApp only if `GeoUtils.hasWhatsApp(p)`.
  The margins of the remaining buttons are adjusted in `layoutMapActions()` so one-button rows do
  not have an empty gap.
- The map attribution TextView and the list footer both open `WebViewActivity` with the
  OpenStreetMap copyright address. The copyright page is a real OSM page; no URL was invented.
- Tapping an empty map hides the card through `MapEventsOverlay`. Tapping the card opens
  `PlaceDetailsDialog`. Favourite updates SQLite and reloads, which also refreshes the open card.
- Rotation: `ExploreFragment` saves filters, tab, sort, map/list mode, origin and
  `selectedPlaceId`. On recreation it restores those fields before the first `load()`, then
  `load()` finds the selected place and reopens the card. `mapHasCentered` resets for the new
  `MapView`, so the camera is centred once.
- `PlaceDialog.openMapPicker` uses a `MapView` inside an `AlertDialog`. The pin image is shifted
  up by half its height so its bottom tip points at the exact map centre. Confirming saves the
  centre coordinates; cancelling closes without changing the old pin. `onDismiss` pauses and
  detaches the map to stop tile work.

## Follow-up fix: why the map showed 403 "Access Blocked"
- **Symptom:** the map showed a tile image reading "403 Access Blocked — App is not following the
  tile usage policy of OpenStreetMap's volunteer-run servers". That picture comes from
  `tile.openstreetmap.org` when it blocks an app's requests, even though it is drawn like a map
  tile (the HTTP status for the image can even look like 200 in a network panel).
- **Root cause in osmdroid 6.1.18:** `TileSourceFactory.MAPNIK` creates its source with
  `FLAG_USER_AGENT_NORMALIZED`. In `TileDownloader.downloadTile`, if the source wants a normalised
  User-Agent, osmdroid calls `Configuration.getInstance().getNormalizedUserAgent()` first. That
  value is built in `DefaultConfigurationProvider.computeNormalizedUserAgent` as
  `packageName + "/" + versionCode`, so our configured `User-Agent` was ignored and requests sent
  `com.example.pawpoint/1`. OSM blocks generic example/library strings because they do not
  identify a real, contactable app. Testing the same tile URL confirmed it: `com.example.pawpoint/1`
  returned the blocked tile, while `PawPoint/1.0 (com.example.pawpoint; Android student project)`
  returned the real map tile.
- **Fix (`util/OsmTileSource`):** subclass/construct an `XYTileSource` with the official URL, the
  copyright text and `TileSourcePolicy(2, FLAG_NO_BULK | FLAG_NO_PREVENTIVE |
  FLAG_USER_AGENT_MEANINGFUL)` — the same limits as MAPNIK, but **without**
  `FLAG_USER_AGENT_NORMALIZED`. Then `TileDownloader` falls back to
  `Configuration.getInstance().getUserAgentValue()`, which `PawPointApp` sets to
  `OverpassQuery.USER_AGENT`. Both `ExploreFragment` and `PlaceDialog` use `OsmTileSource.get()`.
- **Cache detail:** the tile cache folder is keyed by the source name. The new source is named
  `PawPointMapnik` instead of `Mapnik`, so the phone starts a new cache instead of reusing the
  blocked tiles that were already saved. No app-data clearing is required.
- **Rule to remember:** for any free public tile service, identify the app with a stable,
  meaningful User-Agent, keep attribution visible, respect concurrency and do not bulk-download.
  A library's default or "normalised" package name is not a meaningful app identity.

## How Emergency ordering works
- `DBHelper.getPlaces(FILTER_EMERGENCY, ...)` selects all rows with `category = vet`.
- `PlacesFragment.newEmergency(originLat, originLng)` stores the origin in fragment arguments.
  `PlacesFragment.load()` reads those arguments, calls `PlaceArea.filterNear(...)` to remove vets
  without coordinates or farther than 25 km from the origin, then calls `EmergencyOrder.sort(...)`
  and passes the origin to the adapter for distance labels. It hides the name/rating sort menu
  items because Emergency has one fixed order.
- `EmergencyOrder.sort` copies the input list first, so callers' lists are not changed. Its
  comparator checks:
  1. 24-hour vets before others;
  2. inside a group, nearest first when an origin exists;
  3. missing coordinates after places with coordinates;
  4. equal distance (or no origin) sorted by name ignoring case.
- `EmergencyOrder.firstWithPhone` walks the sorted list and returns the first vet accepted by
  `GeoUtils.hasPhone()`; blank numbers and null lists return null. `EmergencyActivity.callTopVet`
  applies the same `PlaceArea.filterNear(...)` and sort before opening the dialer with
  `PlaceActions.call`. If no nearby vet has a phone, it shows a message. It never invents a
  number.
- `EmergencyActivity` starts from the chosen city centre, or a device fix when permission was
  already granted and phone location is enabled. "Use my location" checks the location switch,
  asks for permission if needed, and reloads the embedded `PlacesFragment`; if the switch is off
  it shows the settings dialog. Rotation keeps the origin. The banner says 24-hour hours are
  user-reported.
- Known limit: OpenStreetMap hours are crowd-sourced information, not a live check. The app
  labels this instead of promising that a vet is definitely open.

## Stage 4 follow-up: city list, city scoping, location prompt and empty state
- **Problem found:** choosing Rawalpindi still listed user places saved under Lahore. The old
  Explore SQL checked `p.source <> 'osm' OR city = chosenCity`, so every user place passed even
  when its city was different. Old user rows also had no city saved. Settings accepted any text,
  so a typo such as "lahor" became a new Overpass area search, and Explore showed its empty-state
  card on top of a still-visible map.
- **Fixed city selector:** `CityCoords` stores the 20 supported cities and their centres.
  `supportedCities()` returns the names for the Settings `Spinner`. `normalize()` trims, ignores
  case and returns `null` for unknown text; `PlaceArea` uses that as a whitelist. `AppPrefs`
  normalises on save and read, falling back to Rawalpindi for old gibberish values. A `Spinner`
  is safer than an `EditText` here because the user can only pick a real list item.
- **How `PlaceArea.belongsToCity` decides:**
  - OSM rows must have a cached `city` equal to the chosen city (ignoring case/spaces).
  - User rows with a pin are judged by real distance: within 25 km of the chosen city's centre.
    Rawalpindi and Islamabad are about 13 km apart, so both show under either city, while Lahore
    is far away and never appears.
  - User rows without a pin use their saved `city` if present, otherwise their address text. If
    neither matches, they stay hidden rather than appearing in every city.
  - Unknown cities and null rows return false.
- **Where scoping is applied:** `DBHelper.getExplorePlaces` fetches matching OSM rows plus all
  user rows, then calls `PlaceArea.filterForCity`. `PlacesFragment.load()` applies the same
  filter to ordinary directory lists (not Favourites). Emergency uses `filterNear` instead, so
  only vets near the current origin are listed. Explore and Emergency both empty cleanly when
  nothing matches.
- **Saving new user places:** `PlaceDialog` gives a new user place the chosen city when it has
  none. `SyncRepository` writes optional `city` and reads it back for other phones. The updated
  `firestore.rules` allows `city` only when it is a string of at most 80 characters; republish
  the rules in the Firebase Console so the server uses that check.
- **One-time location prompt:** `MainActivity.promptForLocationOnce()` runs after the first
  frame when `savedInstanceState == null`, guarded by `AppPrefs.isLocationPromptDone()`. It marks
  the prompt done, then asks for fine/coarse permission if missing. If permission is granted but
  `LocationHelper.isLocationEnabled()` is false, it calls `UiUtils.showLocationSettingsDialog`.
  That dialog explains the benefit and opens `Settings.ACTION_LOCATION_SOURCE_SETTINGS` or lets
  the user choose Not now. Explore and Emergency check the same switch before requesting a fix,
  so they guide instead of silently returning no location.
- **Why location off must be checked separately:** permission says the app may ask Android for
  location; the phone's location switch says Android can actually use GPS/network. They are
  different settings. `LocationHelper.isLocationEnabled()` checks the switch, and
  `requestSingle()` returns unavailable immediately when it is off rather than handing back a
  stale last-known fix from another city.
- **Empty results:** `ExploreFragment.emptyResults` is set before `updateViewMode()`.
  `updateViewMode()` hides `listContainer` and `mapContainer` whenever it is true and shows only
  `emptyState`. `onResume()` also avoids resuming the hidden map, and the locate flow resumes it
  once places exist again.

## How WebView works safely
- `WebAddress.isHttpUrl` uses `java.net.URI`: the text must parse, have a scheme and host, and be
  `http` or `https`. This rejects `file:`, `content:`, `javascript:`, `data:`, `ftp:`, `intent:`,
  missing hosts, spaces and newlines. Pure Java makes it unit-testable.
- `WebViewActivity` checks the address before loading. If it is not valid, it shows the bad-URL
  error card instead of asking WebView to load it.
- Settings: JavaScript is enabled because some public pages need it for menus, but there is no
  `addJavascriptInterface`, no file access, no content access, no DOM storage and mixed HTTP/HTTPS
  content is not allowed. This keeps the page inside normal WebView sandboxing.
- `WebViewClient.shouldOverrideUrlLoading` sends `http`/`https` back to WebView (`false`), sends
  `tel`, `mailto` and `geo` to `ACTION_VIEW` to open the dialer/mail/map app, and blocks all other
  schemes (`true`). `onReceivedError` checks `isForMainFrame()` so a failed small image does not
  replace the whole page with the error card.
- `WebChromeClient.onProgressChanged` drives the thin progress bar. `WebViewClient` also hides it
  when loading finishes. The error card has Retry; it calls `loadPage()` again.
- Back handling uses `OnBackPressedCallback`: go back in WebView history when possible, otherwise
  finish the activity. The toolbar arrow uses the same `goBack()`.
- `onSaveInstanceState`/`restoreState` keep the page across rotation. `onDestroy` loads
  `about:blank`, stops loading, removes the WebView from its parent and destroys it.
- `WebViewActivity.open(context, url, title)` is reusable for later welfare pages, but only real
  URLs may be passed. Never invent one.

## POST vs GET (Overpass and general HTTP)
- **GET** asks for a resource at a URL, for example `GET https://overpass-api.de/api/status`. The
  request has no body; any input is in the query string. It is easy to cache and bookmark.
- **POST** sends a body to a URL. Our Overpass call is
  `POST https://overpass-api.de/api/interpreter` with form body `data=<Overpass QL query>`.
  `OverpassApi.search` marks this using Retrofit annotations: `@FormUrlEncoded`, `@POST`,
  `@Header("User-Agent")` and `@Field("data")`.
- The query is long and contains punctuation such as brackets and quotes. Putting it in a form
  body avoids URL length limits and avoids tricky escaping. A POST body is not shown in browser
  history or normal server access logs as readily as a URL query string.
- This POST is **read-only**: it sends a query to the Overpass interpreter and gets JSON back. It
  does not upload or edit a place on OpenStreetMap. Editing OSM would require authentication and a
  different API.
- Overpass can also accept `?data=` in a GET, but the app uses POST because it is the documented
  form style for interpreter queries and because long queries belong in a body. The GET request in
  the Postman collection is only the `/api/status` health check.

## What was tested (and what was not)
- `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon` succeeded after
  the follow-up: debug APK built, **77 tests passed in 13 suites, 0 failures**.
- New Stage 4 tests: `EmergencyOrderTest` (6 tests: 24-hour priority, nearest order, missing
  coordinates, no-origin name order, name tie ignoring case, phone skipping/null handling),
  `WebAddressTest` (3 tests: allowed http/https forms and rejected schemes/bad addresses) and
  `OsmTileSourceTest` (3 tests: official URL/cache name, own User-Agent instead of normalised
  package id, and OSM concurrency/no-bulk/no-preventive limits).
- Stage 4 follow-up adds 11 tests: `CityCoordsTest` (4 tests: supported city list, casings and
  whitespace, unknown/gibberish rejection and city centre lookup) and `PlaceAreaTest` (7 tests:
  OSM city matching, user pin distance, Rawalpindi/Islamabad overlap, saved city/address
  fallback, unknown/null handling, directory filtering, and Emergency near filtering).
- Live tile check from the development machine: requesting a tile with `User-Agent:
  com.example.pawpoint/1` returned the 403 blocked image, while the same URL with
  `PawPoint/1.0 (com.example.pawpoint; Android student project)` returned a real map tile.
- No phone or emulator is attached to the coding environment. Not yet phone-tested: the map
  showing real tiles again, the post-login location prompt and Open settings flow, spinner city
  changes, Lahore user places hidden under Rawalpindi, empty results hiding the map, runtime
  permission allow/deny/approximate, location fix/timeout, marker/card taps, picker drag/save/
  cancel, Emergency origin/button call, WebView flows, and light/dark mode.

## Small exercises (try them yourself)
1. Open `util/EmergencyOrder.java`. Change the first comparison so `open24` is ignored (sort
   only by distance/name). Run `.\gradlew.bat testDebugUnitTest --console=plain --no-daemon`.
   Which test fails and why? Restore the 24-hour check. Then explain why the method copies the
   input list before sorting.
2. Open `fragment/ExploreFragment.java`. Find `CITY_ZOOM`, `DEVICE_ZOOM` and `COUNTRY_ZOOM`.
   Change `CITY_ZOOM` to `10.0`, build and test the map on a phone. Compare what you see with
   `COUNTRY_ZOOM = 5.0`. Why are there separate min/max limits and an initial zoom? Restore the
   value.
3. Open `util/WebAddress.java`. Temporarily allow `"mailto"` as well as http/https by adding it
   to the final return check. Run `.\gradlew.bat testDebugUnitTest --console=plain --no-daemon`.
   Which test fails? Explain why clicking a `mailto:` link should open the mail app instead of
   loading inside the WebView. Restore the file.

## Follow-up exercises (try them yourself)
4. Open `util/PlaceArea.java`. Find `NEAR_CITY_KM`. Change `25.0` to `5.0` and run
   `.\gradlew.bat testDebugUnitTest --console=plain --no-daemon`. Which test fails and why?
   Explain why a user-pinned Islamabad place should still appear for Rawalpindi at 25 km but not
   at 5 km. Restore `25.0`.
5. Open `util/CityCoords.java`. Add `"lahor"` to the `CITIES` array (deliberately misspelled).
   Run the tests. Does `normalize("lahor")` now accept it? Explain why a fixed `Spinner` in
   Settings is safer than letting the user type any city name. Remove the misspelled entry.
6. Open `fragment/ExploreFragment.java`. In `updateViewMode()`, temporarily change
   `boolean showMap = !emptyResults && mapMode;` to `boolean showMap = mapMode;`. Build and open
   Explore with a search that matches nothing, in Map mode. Explain what appears underneath the
   empty card and why the old code had that bug. Restore `!emptyResults &&`.
