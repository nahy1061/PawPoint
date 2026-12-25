# Stage 3 learning notes: Explore, Overpass, Retrofit and place reports

## What this stage does
- The Explore bottom tab is now a real screen. The **Places** tab lists vets, pet shops and
  shelters. The **Prices** tab is an honest placeholder because the price board is built in
  Stage 7. No fake prices were added.
- Users can filter by category chip (All, Vets, Pet Shops, Shelters) and by **Open 24 hours**,
  search by name/address, and sort by distance, name or rating. Changing the city in Settings
  changes the Explore results.
- The app calls the free **Overpass API** with **Retrofit** and reads its JSON with **Gson**.
  Results are mapped to `Place` rows, saved in **SQLite version 4**, and reused when offline.
- Cards have **Call**, **WhatsApp**, **Directions** and **Favourite** actions. The three-dot menu
  adds **Report wrong info**. Long-press shows **Edit / Delete** only for places the signed-in
  user added. Call and WhatsApp buttons/menu items are hidden when the place has no usable
  number for them; Directions always stays.
- Users add or edit their own places (with an optional WhatsApp number). Other users' places and
  OpenStreetMap rows are read-only in the app. OSM rows are labelled "OSM" and their ratings are
  never invented.
- The old fictional sample places were removed in database version 4. No fake place, phone
  number or WhatsApp number is inserted anywhere. (Home's separate Stage 1 reminder, quick
  actions and tip still keep their "Sample" / "Needs vet review" labels.)
- Explore stays inside the app's green family for interactive controls: teal active tabs/chips,
  white inactive pills, soft mint card actions with `pp_mint_text`. Small tags have gentle
  accent colours: Vet mint, Pet shop peach, Shelter rose, 24 hours honey, OSM sage. (We first
  tried strong blue/peach/sun roles, then removed them because the blue clashed with the green
  theme in light mode; the soft tags came later and avoid blue completely.)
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
| SQLite versioning and cleanup | `DBHelper.DB_VERSION = 4`, `onUpgrade` | New columns (`whatsapp`, `lat`, `lng`, `osm_id`, `city`) are added to existing phones without losing old rows. Upgrade step 4 removes old fictional sample places and their favourites, while keeping user-added and OSM rows. |
| Green colour family + night mode | `res/values/colors.xml`, `res/values-night/colors.xml`, `bg_btn_primary`, `bg_pill_white`, `bg_chip`, `bg_icon_circle`, `bg_card_action_mint`, `pp_mint_text` | Staying inside one colour family looks calmer than mixing strong blue and green. Teal marks active controls, soft mint marks quiet surfaces; `pp_mint_text` keeps small text readable on mint. Drawables point at `@color/...`, so Android swaps light/night values automatically when the same colour name exists in both files. |
| Active/inactive toggles | `ExploreFragment.styleToggle`, `updateTabStyles`, `updateChips` | A selected chip/tab uses the bright teal button (`bg_btn_primary`) with `pp_on_primary` text; an unselected one uses a white pill (`bg_pill_white`) with navy text. One small method styles all tabs and chips. |
| Category and tag colours | `util/PlaceBadges`, `PlaceAdapter.bindCategory` is gone (now `PlaceBadges.bindCategory`) | The category picks both the icon/label and a soft tag colour: Vet = mint, Pet shop = peach, Shelter = rose. `bind24h` makes the 24-hour tag honey and `bindSource` makes OSM sage (Sample peach). Keeping the rules in one tiny helper means the list card and the Stage 4 map bottom card colour tags the same way. |
| Honest contact actions | `GeoUtils.hasPhone`, `whatsappNumber`, `hasWhatsApp`; `PlaceAdapter`; `PlaceDetailsDialog` | OSM data often has no phone or WhatsApp. Pure helper methods decide what is usable; the card hides missing buttons, the popup hides matching items and details say "not listed". No number is invented, and the helper logic is unit tested. |
| Local cache + TTL | `DBHelper.cacheOsmPlaces`, `AppPrefs` OSM sync keys, `SyncPolicy.shouldRefreshOsm`, `ExploreFragment` | A network list should still show something offline. Rows are matched by `osm_id` so refreshing updates them and keeps favourites. Refresh happens after 24 hours, on city change, or when the user taps Refresh/Retry. |
| Loading / offline / error / empty states | `ExploreFragment`, `fragment_explore.xml`, `strings.xml` | Network calls can be slow or fail. The screen shows loading, an offline/error banner with Retry, an informational banner when a city has no OSM results, or an empty message. |
| Pure filtering and sorting | `util/PlaceFilter.java` | Category, 24-hour, search, distance and rating sorting are plain logic, so JUnit tests can check them quickly. |
| Haversine distance | `util/GeoUtils.distanceKm` | Converts latitude/longitude to kilometres for "x km away" and distance sorting. Missing coordinates return -1 and sort last. |
| Phone normalisation | `GeoUtils.whatsappDigits`, `PlaceActions.whatsApp` | `wa.me` needs digits only. A Pakistani local `03...` number becomes `923...`. No SMS/call permission is needed for `ACTION_DIAL` or a `wa.me` link. |
| Implicit intents | `util/PlaceActions.java` | Call opens the dialer, WhatsApp opens a `wa.me` link, Directions opens a `geo:` map link. `try/catch` handles phones with no matching app. |
| Menus and ownership checks | `adapter/PlaceAdapter.java`, `fragment/ExploreFragment.java`, `fragment/PlacesFragment.java`, `util/PlaceDialog.java` | Toolbar options, long-press context menu and popup menu each call the same listener. Ownership is checked when building the menu and again before edit/delete. |
| Firestore rules + deterministic ids | `data/repo/PlaceReportRepository.java`, `firestore.rules` (`placeReports`) | A report id `uid_placeKey` gives one report per user per place. Rules enforce the reporter uid, valid fields and the id prefix on the server, because hiding a button is not security. |
| State saving | `ExploreFragment.onSaveInstanceState` | Category, 24-hour filter, query, tab and sort survive rotation. |

## Follow-up details you should be able to explain

### 1. Removing the built-in sample places safely
- `DBHelper` changed from version 3 to version 4. `onCreate()` no longer calls the old
  `seedPlaces()` method, so a fresh install starts with no fictional directory rows.
- On an existing phone, `onUpgrade()` runs the `oldVersion < 4` block. It first deletes
  favourites whose `place_id` belongs to a sample row, then deletes `places` rows where
  `source = 'sample'`. Deleting favourites first avoids leaving favourite links to places that
  no longer exist.
- Only `source = 'sample'` rows are deleted. User-added rows (`source = user`), cached
  OpenStreetMap rows (`source = osm`), and Home's Stage 1 sample reminder/tip are not touched.
- With no rows yet, `ExploreFragment.load()` shows the friendly `places_empty_none` message
  ("No places loaded yet...") instead of pretending places exist.
- Why not just delete the seed method? Because phones that installed older versions already
  have the sample rows saved in SQLite, and only an upgrade migration can clean those up.

### 2. Why Explore went back to a green family
- The first version gave each category/action its own hue: teal for Vets, peach for Pet shops and
  WhatsApp, blue for Shelters/Directions/OSM, and warm sun for 24-hour/ratings. It was colourful,
  but in light mode the blue and the green brand colour competed with each other and the screen
  looked messy. This is why the blue/peach/sun colours and drawables were removed.
- The final rule is simpler: stay inside the green family. `pp_primary`/teal is for active things
  (selected tab, selected chip, primary buttons). White pills (`bg_pill_white`) are inactive.
  Soft mint (`pp_surface_mint`, `pp_mint_edge`) is for badges, category icon circles and card
  action buttons (`bg_card_action_mint`). `pp_mint_text` is a darker green ink for small text on
  mint, so it is easier to read than bright teal on mint.
- Category identity came first from the **icon and text badge** (Vet / Pet shop / Shelter) inside
  one mint style. A later follow-up added colour without bringing back the clash: `PlaceBadges`
  gives each small tag a soft background + readable ink (mint for Vet, peach for Pet shop, rose
  for Shelter, honey for 24 hours, sage for OSM). Tabs, chips and buttons are still green only.
- `values/colors.xml` and `values-night/colors.xml` still define the same names with different
  values. Android picks the night file when dark mode is on, including when the user chooses
  Dark in Settings. All drawables use `@color/...`, so changing a colour token updates both the
  background and its matching text in the right theme.
- `bg_btn_primary` is a **layer-list**: a darker bottom layer shows through because the top layer
  is pushed up by `android:bottom="4dp"`. That gives the thick bottom edge used across the app.
- `ExploreFragment.styleToggle(pill, active)` now takes only the pill and a boolean. Active pills
  use `bg_btn_primary` + `pp_on_primary`; inactive pills use `bg_pill_white` + `pp_secondary`.
  All tabs and chips share the same rule, so no chip has a stray colour.
- `bg_card_action_mint` is a `shape` with a 1dp mint stroke and 24dp corners, used by all card
  action buttons (`PawPoint.CardAction`). The 24-hour, source and category badges reuse
  `bg_chip` + `pp_mint_text`.
- Lesson: variety can come from **lightness and shape** (dark teal, soft mint, white, rounded
  pills), not only from new hues. Two strong cool colours (blue + teal-green) usually fight for
  attention in the same view.

### 3. Handling missing phone and WhatsApp numbers
- `GeoUtils.hasPhone(place)` checks for a non-blank phone. `GeoUtils.whatsappNumber(place)`
  returns the saved WhatsApp number, or the phone when WhatsApp is empty. `hasWhatsApp(place)`
  checks whether `whatsappDigits(...)` is long enough for a real `wa.me` link.
- In `PlaceAdapter`, missing Call/WhatsApp buttons become `GONE`; `Directions` stays visible.
  Because spaces were removed from XML, margins are set in code with `setMarginStart(gap)`:
  first visible button has no start margin, the next visible one gets `8dp`. This keeps
  one-button and two-button rows tidy.
- The same flags hide `popup_call` and `popup_whatsapp` in the three-dot menu. A hidden button
  cannot be tapped by accident, and there is no fake "not available" number.
- `PlaceDetailsDialog` shows the same "Phone/WhatsApp: not listed for this place." line when
  both are missing, so a user who opens details understands why the buttons are absent.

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
  copy and rules also require the owner. Legacy sample and OSM rows never sync.
- `ReportDialog` sends a reason from a fixed list. `PlaceReportRepository` writes
  `placeReports/{reporterUid}_{placeKey}`. Reporting the same place again updates the same
  document instead of creating duplicates. The reporter can read only their own reports; the app
  owner reviews them in the Firebase console.
- Publish the updated `firestore.rules` in the Firebase console before testing reports.

## What was tested (and what was not)
- Local JUnit tests: run `.\gradlew.bat testDebugUnitTest --console=plain`. **54 tests pass**
  (0 failures). They cover query building and escaping, Overpass mapping, Explore filters/sorting,
  distances, WhatsApp number conversion, contact availability, OSM cache refresh rules,
  ownership and report ids.
- Build: `.\gradlew.bat assembleDebug --console=plain` passes.
- Live Overpass check: the Lahore query returned HTTP 200 with 16 elements; the `/api/status`
  check returned HTTP 200. The Postman JSON file was parsed as valid JSON.
- The user published the updated `firestore.rules` and phone-tested the earlier Stage 3 build
  through Postman step 7 (Explore data, filters/search/sort, own-place add/edit/delete and
  reports working with the published rules).
- Postman step 8 was done by the user with option B (manual request): `POST
  https://overpass-api.de/api/interpreter`, `User-Agent` header, and `data` form field. The
  Rawalpindi query returned HTTP 200 JSON with 3 elements. Each element is one map node/way with
  coordinates and tags; one node had no `phone` tag, so the app correctly hides Call/WhatsApp.
- **Not yet phone-tested after this follow-up:** the database v3 -> v4 cleanup on an upgraded
  phone, the final green colour pass in light mode, and hidden Call/WhatsApp actions. Night mode
  has not been visually checked after the green pass. No phone or emulator is attached to the
  coding environment.

## Small exercises (try them yourself)
1. Open `util/OverpassQuery.java` and change `RADIUS_METERS` from `20000` to `10000`. Run
   `.\gradlew.bat testDebugUnitTest`. Read which test fails and why. Change it back, then test the
   Rawalpindi request in Postman and compare the number of places with a 20 km search.
2. Open `res/values/colors.xml` and `res/values-night/colors.xml`. Find `pp_primary` and
   `pp_mint_text`. Change them in **both** files to a different green that still lets
   `pp_on_primary` text read clearly on buttons. Build and switch the phone between Light and
   Dark mode. Which tabs, chips and buttons changed? Explain why Android can swap the colour
   without changing `bg_btn_primary.xml`, and why changing only one file breaks the light/dark
   match. Restore the files.
3. Add one new item to `report_reasons` in `res/values/strings.xml` (for example, "Duplicate
   place"). Report an OpenStreetMap place from Explore with the new reason. In the Firebase
   console find `placeReports/{your uid}_osm_{osm_id}`. Explain why the document id is
   predictable and why reporting the same place a second time updates one document instead of
   making two. (Sample places were removed, so reports now use the OSM id branch in
   `PlaceReportRepository.placeKey`.)
