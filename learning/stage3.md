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
- Explore uses colour roles instead of only green: teal = primary/Vets, peach = Pet shops and
  WhatsApp, soft blue = Shelters/Directions/OSM, warm sun = 24-hour/ratings. Each colour has a
  light and a night value.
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
| Colour roles + night mode | `res/values/colors.xml`, `res/values-night/colors.xml`, `res/drawable/bg_pill_*`, `bg_btn_*`, `bg_card_action_*`, `bg_icon_circle_*`, `bg_chip_*` | One meaning per colour (teal/vet, peach/shop, blue/shelter, sun/24h) is easier to understand than random colours. Drawables point at `@color/...`, so Android swaps the light/night value automatically when the same colour name exists in both files. |
| Active/inactive toggles | `ExploreFragment.styleToggle`, `updateTabStyles`, `updateChips` | A selected chip/button uses its bright colour and dark readable text; an unselected one uses a soft pill in the same family. Passing the four resource ids keeps one small method instead of repeating code five times. |
| Category styling | `PlaceAdapter.bindCategory` | The category chooses the icon, icon-circle background, icon tint and text badge together, so a shop is always peach and a shelter always blue on every screen that uses `PlaceAdapter`. |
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

### 2. Why the app uses colour roles
- `pp_primary`/teal stays the main brand colour and means **Vet**.
- Peach (`pp_peach`, `pp_peach_light`, `pp_peach_text`) means **Pet shop** and **WhatsApp**.
- Soft blue (`pp_accent_blue`, `pp_blue_soft`, `pp_blue_border`) means **Shelter**,
  **Directions** and the **OSM** badge.
- Warm sun (`pp_warning`, `pp_sun_soft`, `pp_sun_border`, `pp_sun_text`) means **24 hours**
  and ratings.
- `values/colors.xml` and `values-night/colors.xml` define the same names with different
  values. Android picks the night file when dark mode is on, including when the user chooses
  Dark in Settings. Soft mint/blue pills use their own readable inks (`pp_mint_text`,
  `pp_blue_text`), because bright teal/blue is fine on a white card but weaker as small text on
  a soft background. Keep text colours readable in both files.
- Buttons (`bg_btn_primary`, `bg_btn_peach`, `bg_btn_blue`, `bg_btn_sun`) are **layer-lists**:
  a dark bottom layer shows through because the top layer is pushed up by `android:bottom="4dp"`.
  That gives the thick bottom edge. Soft pills use a `shape` with a small stroke instead.
- `ExploreFragment.styleToggle(pill, active, activeBg, inactiveBg, activeText, inactiveText)`
  swaps the background and text colour for tabs and chips. Inactive chips are not plain white:
  each keeps its own soft colour family so the screen has variety without losing meaning.
- `PlaceAdapter.bindCategory()` chooses the category icon, circle background, icon tint and
  badge text/colour in one place. The XML `app:tint` on `img_category` was removed because
  `setColorFilter()` now sets the tint from code.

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
- **Not yet phone-tested after this follow-up:** the database v3 -> v4 cleanup on an upgraded
  phone, the new colours in light mode, and hidden Call/WhatsApp actions. Night mode has not
  been visually checked yet. No phone or emulator is attached to the coding environment.
- **Still pending:** manually importing/running the Postman collection in the Postman app
  (step 8). Live HTTP calls were checked with curl instead.

## Small exercises (try them yourself)
1. Open `util/OverpassQuery.java` and change `RADIUS_METERS` from `20000` to `10000`. Run
   `.\gradlew.bat testDebugUnitTest`. Read which test fails and why. Change it back, then test the
   Rawalpindi request in Postman and compare the number of places with a 20 km search.
2. Open `res/values/colors.xml` and `res/values-night/colors.xml`. Find `pp_blue_soft` and
   `pp_blue_border`. Change them in **both** files to a new soft colour (keep `pp_accent_blue`
   text readable on it), build, and switch the phone between Light and Dark mode. Which badge,
   chip and action button changed? Explain why Android can swap the colour without changing
   `bg_pill_blue_soft.xml`, and why changing only one file would break contrast. Restore the files.
3. Add one new item to `report_reasons` in `res/values/strings.xml` (for example, "Duplicate
   place"). Report an OpenStreetMap place from Explore with the new reason. In the Firebase
   console find `placeReports/{your uid}_osm_{osm_id}`. Explain why the document id is
   predictable and why reporting the same place a second time updates one document instead of
   making two. (Sample places were removed, so reports now use the OSM id branch in
   `PlaceReportRepository.placeKey`.)
