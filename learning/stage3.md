# Stage 3 learning notes: Explore, Overpass, Retrofit and place reports

## What this stage does
- The Explore bottom tab is now a real screen. The **Places** tab lists vets, pet shops and
  shelters. The **Prices** tab is an honest placeholder because the price board is built in
  Stage 7. No fake prices were added.
- Users can filter by category chip (All, Vets, Pet Shops, Shelters) and by **Open 24 hours**,
  search by name/address, and sort by distance, name or rating. Changing the city in Settings
  changes the Explore results.
- The app calls the free **Overpass API** with **Retrofit** and reads its JSON with **Gson**.
  Results are mapped to `Place` rows, saved in **SQLite version 3**, and reused when offline.
- Cards have **Call**, **WhatsApp**, **Directions** and **Favourite** actions. The three-dot menu
  adds **Report wrong info**. Long-press shows **Edit / Delete** only for places the signed-in
  user added.
- Users add or edit their own places (with an optional WhatsApp number). Other users' places and
  OpenStreetMap rows are read-only in the app. Sample rows are clearly marked "Sample" and OSM rows
  "OSM". OSM ratings are never invented.
- `postman/PawPoint-Overpass.postman_collection.json` lets you test the same Overpass requests in
  Postman. `.idea/` IDE files are no longer tracked by Git.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| REST API + JSON | `data/remote/OverpassApi.java`, `OverpassResponse.java`, `OverpassElement.java` | The Overpass server is a web API. Retrofit describes the HTTP call, and Gson fills small Java classes from the JSON response. |
| Retrofit annotations | `OverpassApi.search` (`@FormUrlEncoded`, `@POST`, `@Header`, `@Field`) | The call is a form POST with a field named `data`; Retrofit turns the method call into that HTTP request. |
| Manual mapping + pure Java | `data/remote/OverpassMapper.java` | The API JSON is not our database shape. Keeping the mapping pure Java makes it easy to unit test without Android or internet. |
| Query building + escaping | `util/OverpassQuery.java` | The query is text (Overpass QL). City names must be escaped so quotes cannot break the query. Known cities use coordinates; unknown names fall back to an Overpass area name. |
| User-Agent and attribution | `OverpassQuery.USER_AGENT`, `OverpassQuery.ATTRIBUTION`, `OverpassRepository` | Free public APIs should know which app is calling, and OpenStreetMap data needs credit. No API key is needed. |
| SQLite versioning | `DBHelper.DB_VERSION = 3`, `onUpgrade` | New columns (`whatsapp`, `lat`, `lng`, `osm_id`, `city`) are added to existing phones without losing old rows. |
| Local cache + TTL | `DBHelper.cacheOsmPlaces`, `AppPrefs` OSM sync keys, `SyncPolicy.shouldRefreshOsm`, `ExploreFragment` | A network list should still show something offline. Rows are matched by `osm_id` so refreshing updates them and keeps favourites. Refresh happens after 24 hours, on city change, or when the user taps Refresh/Retry. |
| Loading / offline / error / empty states | `ExploreFragment`, `fragment_explore.xml`, `strings.xml` | Network calls can be slow or fail. The screen shows loading, an offline/error banner with Retry, an informational banner when a city has no OSM results, or an empty message. |
| Pure filtering and sorting | `util/PlaceFilter.java` | Category, 24-hour, search, distance and rating sorting are plain logic, so JUnit tests can check them quickly. |
| Haversine distance | `util/GeoUtils.distanceKm` | Converts latitude/longitude to kilometres for "x km away" and distance sorting. Missing coordinates return -1 and sort last. |
| Phone normalisation | `GeoUtils.whatsappDigits`, `PlaceActions.whatsApp` | `wa.me` needs digits only. A Pakistani local `03...` number becomes `923...`. No SMS/call permission is needed for `ACTION_DIAL` or a `wa.me` link. |
| Implicit intents | `util/PlaceActions.java` | Call opens the dialer, WhatsApp opens a `wa.me` link, Directions opens a `geo:` map link. `try/catch` handles phones with no matching app. |
| Menus and ownership checks | `adapter/PlaceAdapter.java`, `fragment/ExploreFragment.java`, `fragment/PlacesFragment.java`, `util/PlaceDialog.java` | Toolbar options, long-press context menu and popup menu each call the same listener. Ownership is checked when building the menu and again before edit/delete. |
| Firestore rules + deterministic ids | `data/repo/PlaceReportRepository.java`, `firestore.rules` (`placeReports`) | A report id `uid_placeKey` gives one report per user per place. Rules enforce the reporter uid, valid fields and the id prefix on the server, because hiding a button is not security. |
| State saving | `ExploreFragment.onSaveInstanceState` | Category, 24-hour filter, query, tab and sort survive rotation. |

## How an Explore refresh works
1. `ExploreFragment.onResume()` reads the city from `AppPrefs`, gets city-centre coordinates from
   `CityCoords`, loads SQLite rows with `DBHelper.getExplorePlaces(city)`, filters/sorts them with
   `PlaceFilter`, and shows them immediately from cache.
2. `refreshPlaces()` checks `NetworkUtils.isOnline()`. Offline: show cached rows and an offline
   banner with Retry.
3. `SyncPolicy.shouldRefreshOsm()` decides if a download is needed (force, new city, no previous
   sync, or older than 24 hours).
4. `OverpassRepository.fetchAndCache()` asks `OverpassQuery` for the query text, then Retrofit
   calls `POST https://overpass-api.de/api/interpreter` with form field `data`.
5. On success, `OverpassMapper.map()` builds `Place` rows, `DBHelper.cacheOsmPlaces()` stores them
   and returns the count. `ExploreFragment` saves the sync time and reloads.
6. Errors show a message and keep cached rows. An empty result for a city shows an informational
   message, not a crash.

## Add, edit, delete and report
- `PlaceDialog` adds a row with `source = user`, `ownerUid = signed-in uid`, `updatedAt = now` and
  coordinates 0 until the Stage 4 map picker exists. Editing updates the same row. Saving calls
  `SyncRepository.syncIfSignedIn()`.
- `SyncRepository` now **reads all public places** so Explore can discover other users' places. It
  **writes only rows owned by the signed-in user**. `deleteRemotePlace()` deletes the owner's cloud
  copy and rules also require the owner. Sample and OSM rows never sync.
- `ReportDialog` sends a reason from a fixed list. `PlaceReportRepository` writes
  `placeReports/{reporterUid}_{placeKey}`. Reporting the same place again updates the same
  document instead of creating duplicates. The reporter can read only their own reports; the app
  owner reviews them in the Firebase console.
- Publish the updated `firestore.rules` in the Firebase console before testing reports.

## What was tested (and what was not)
- Local JUnit tests: run `.\gradlew.bat testDebugUnitTest --console=plain`. Tests cover query
  building and escaping, Overpass mapping, Explore filters/sorting, distances, WhatsApp number
  conversion, OSM cache refresh rules, ownership and report ids.
- Build: `.\gradlew.bat assembleDebug --console=plain`.
- Live Overpass check: the Lahore query from the Postman collection returned HTTP 200 with 16
  elements; the `/api/status` check returned HTTP 200. The Postman JSON file was parsed as valid
  JSON.
- Not tested on a phone/emulator in this environment because no device or emulator was attached.
  UI flows, Android intents, offline switching and rotation still need a phone test. Firestore
  report writes need the updated rules published first; the Firebase rules emulator was not run.

## Small exercises (try them yourself)
1. Open `util/OverpassQuery.java` and change `RADIUS_METERS` from `20000` to `10000`. Run
   `.\gradlew.bat testDebugUnitTest`. Read which test fails and why. Change it back, then test the
   Rawalpindi request in Postman and compare the number of places with a 20 km search.
2. Add another city to `util/CityCoords.java` (for example, find Gilgit's approximate centre
   coordinates and add `add("Gilgit", ...)`). Write a small test for `CityCoords.find("gilgit")`,
   run it, then set the city in Settings on a phone and refresh Explore. Explain why a city not in
   the list uses the area-name fallback and can show zero OpenStreetMap results even when the
   network works.
3. Add one new item to `report_reasons` in `res/values/strings.xml` (for example, "Duplicate
   place"). After publishing the rules, report a Sample place with the new reason. In the Firebase
   console find `placeReports/{your uid}_sample_{id}`. Explain why the document id is predictable
   and why reporting the same place a second time updates one document instead of making two.
