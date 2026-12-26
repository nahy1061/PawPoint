# Stage 4 learning notes: Map, location, bottom card, Emergency and WebView

## What this stage does
- **Explore** now has a **Map / List** switch. The map uses **osmdroid 6.1.18** with free
  OpenStreetMap tiles and coloured place pins. A user-location pin appears when the phone gives
  a location. The OpenStreetMap credit link stays visible on the list footer and on the map.
- Tapping a place pin opens a **bottom card** with name, address, distance, category, optional
  24-hour/source tags, Favourite, Call, WhatsApp and Directions. Missing Call/WhatsApp buttons
  stay hidden. Tapping the card opens full details; closing the card or tapping empty map space
  hides it.
- **Location is optional.** The app asks for permission only when the user taps a locate button
  (or reuses permission the user already granted). If permission is denied, location is off, or
  no fix arrives, the app keeps working from the chosen city centre and explains why.
- Add/Edit place has an optional **Pick on map** pin picker. It saves the map-centre latitude and
  longitude; no pin is stored as `0,0`.
- **Emergency** now lists all saved vets, sorted **24-hour first, then nearest**. The origin is the
  phone location when available, otherwise the chosen city centre.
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
| SQLite filter change | `DBHelper.getPlaces` (`FILTER_EMERGENCY`) | Emergency used to fetch only 24-hour vets. It now fetches all vets and lets `EmergencyOrder` do the visible ordering. |
| Map picker dialog | `PlaceDialog.openMapPicker`, `pickerCenter` | A dialog can hold its own `MapView`. The centre point plus the fixed pin is the chosen coordinate. `onResume`/`onPause`/`onDetach` follow the dialog's life. |
| WebView routing | `util/WebAddress`, `WebViewActivity.openOutsideOrBlock` | Web content must stay within a small, safe set of URL schemes. Only `http`/`https` loads inside; phone/mail/map links open other apps; everything else is blocked. |
| WebView client callbacks | `WebViewActivity` (`WebChromeClient`, `WebViewClient`) | One callback updates the progress bar; another handles main-frame load errors; another decides what happens when a link is tapped. |
| WebView lifecycle | `WebViewActivity.onResume/onPause/onSaveInstanceState/onDestroy` | WebView holds a lot of memory and timers. Pausing, saving state, stopping loads and destroying it prevents leaks and preserves the page across rotation. |

## How location flows (and why it can fail safely)
1. The manifest declares coarse and fine location. Declaring permission does **not** show a
   dialog by itself.
2. On Explore, tapping the locate button or menu item calls `locateMe()`. If permission is not
   granted, `locationPermissionLauncher` shows the Android dialog. If it is granted, the app calls
   `requestDeviceLocation()`.
3. On Explore `onResume()`, the app tries one automatic fresh fix only when permission was
   already granted earlier and it has not tried yet in this screen instance. Otherwise the chosen
   city origin is used.
4. `LocationHelper.requestSingle()` checks permission again, picks GPS when fine permission is
   granted and GPS is enabled, otherwise the network provider. If no provider is usable it uses
   the best last-known location immediately.
5. On Android 11+ it calls `LocationManager.getCurrentLocation(provider, cancelSignal, ...)`. On
   older versions it registers a `LocationListener` with `requestSingleUpdate`.
6. A `Handler` posts a 12-second timeout. Whichever happens first — fresh fix, provider disabled,
   old-last-known fallback, error or timeout — marks the request done. Later callbacks are ignored.
7. `ExploreFragment` receives the fix on the main thread, stores `usingDeviceLocation`,
   `deviceLat` and `deviceLng`, updates the adapter origin, reloads the list, moves the map and
   shows "Near you". If location fails, `onLocationFailed()` restores the city origin and shows
   a banner. Emergency uses the same idea with its own origin label.
8. Why store the last device location in saved state? After rotation the screen can keep using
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
- `DBHelper.getPlaces(FILTER_EMERGENCY, ...)` now selects all rows with `category = vet`.
- `PlacesFragment.newEmergency(originLat, originLng)` stores the origin in fragment arguments.
  `PlacesFragment.load()` reads those arguments, calls `EmergencyOrder.sort(...)` and passes the
  origin to the adapter for distance labels. It hides the name/rating sort menu items because
  Emergency has one fixed order.
- `EmergencyOrder.sort` copies the input list first, so callers' lists are not changed. Its
  comparator checks:
  1. 24-hour vets before others;
  2. inside a group, nearest first when an origin exists;
  3. missing coordinates after places with coordinates;
  4. equal distance (or no origin) sorted by name ignoring case.
- `EmergencyOrder.firstWithPhone` walks the sorted list and returns the first vet accepted by
  `GeoUtils.hasPhone()`; blank numbers and null lists return null. `EmergencyActivity.callTopVet`
  then opens the dialer with `PlaceActions.call`. If no vet has a phone, it shows a message. It
  never invents a number.
- `EmergencyActivity` starts from the chosen city centre, or a device fix when permission was
  already granted. "Use my location" asks for permission and reloads the embedded
  `PlacesFragment`. Rotation keeps the origin. The banner says 24-hour hours are user-reported.
- Known limit: OpenStreetMap hours are crowd-sourced information, not a live check. The app
  labels this instead of promising that a vet is definitely open.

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
- `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon` succeeded:
  debug APK built, **66 tests passed in 11 suites, 0 failures**.
- New Stage 4 tests: `EmergencyOrderTest` (6 tests: 24-hour priority, nearest order, missing
  coordinates, no-origin name order, name tie ignoring case, phone skipping/null handling),
  `WebAddressTest` (3 tests: allowed http/https forms and rejected schemes/bad addresses) and
  `OsmTileSourceTest` (3 tests: official URL/cache name, own User-Agent instead of normalised
  package id, and OSM concurrency/no-bulk/no-preventive limits).
- Live tile check from the development machine: requesting a tile with `User-Agent:
  com.example.pawpoint/1` returned the 403 blocked image, while the same URL with
  `PawPoint/1.0 (com.example.pawpoint; Android student project)` returned a real map tile.
- No phone or emulator is attached to the coding environment. Not yet phone-tested after the tile
  fix: the map showing real tiles again, runtime permission allow/deny/approximate, location fix
  and timeout, marker/card taps, picker drag/save/cancel, Emergency ordering/origin/button call,
  WebView progress/error/retry/back/rotation, and light/dark mode appearance.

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
