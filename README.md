# PawPoint

Android app (Java + XML) to find vets, pet shops and shelters, built for Mobile Application Development coursework.
Package: `com.example.pawpoint` | minSdk 24 | targetSdk 36

## Assignment 2: common screens
| Screen | Class | Layout used |
|---|---|---|
| Splash (logo, then Login) | `SplashActivity` | ConstraintLayout |
| Login | `LoginActivity` | ConstraintLayout |
| Register (name, email, password, confirm) | `RegisterActivity` | LinearLayout |
| Forgot password (Firebase emailed reset link) | `ForgotPasswordActivity` | LinearLayout |
| Dashboard (module cards) | `MainActivity` | GridLayout (2 columns) |
| Profile + Logout | `ProfileActivity` | LinearLayout |

- Input validation: `util/Validators.java` (name, email, password rules, confirm match, phone).
- Accounts use Firebase Authentication (email + password, and Google Sign-In). Forgot password sends a real Firebase reset email.
- Google Sign-In uses `play-services-auth` (`GoogleAuthHelper` + `AuthRepository.signInWithGoogleToken`). It needs the debug SHA-1 added in Firebase and the updated `google-services.json` in `app/`.
- Firebase error codes are turned into friendly messages by `util/AuthErrorMapper.java`.
- Register creates the account and a `users/{uid}` profile, then signs out so the user logs in from the Login screen.
- Resources: `strings.xml`, default colours in `values/colors.xml` and night-mode colours in `values-night/colors.xml`.
- Navigation uses explicit Intents between Activities.
- There is no built-in demo account. Create one with Register (or add a user in the Firebase console).

## Assignment 3: adapters, data, menus and navigation
- **Adapter:** `adapter/PlaceAdapter.java` (custom RecyclerView adapter).
- **Data source:** local SQLite database, `data/DBHelper.java` (tables `users` and `places`).
- **Options menu:** search, add place, sort by name / rating (`menu_places.xml`), and Profile / Logout on the dashboard (`menu_main.xml`).
- **Context menu:** long-press a place for Edit / Delete.
- **Popup menu:** three-dot button on a place for Call / Directions / Add to favourites.
- **Tab navigation:** Vets / Pet Shops / Shelters (`PlacesActivity`, TabLayout + ViewPager2).
- **Navigation drawer:** on the dashboard (`MainActivity`) with links to every module.
- Also: Favourites screen and an Emergency screen (24-hour vets with a call button).

## Navigation flow
Splash -> Login -> Home (bottom tabs) -> Vets / Pet Shops / Shelters (tabs), Favourites, Emergency, Profile.
Login -> Register, Login -> Forgot password -> Firebase sends a reset email -> back to Login.

## Redesign (Stage 1): shell, Home and design system
- **Bottom navigation:** 5 tabs on `MainActivity` - Home, Explore, Guide, My Pets, Community.
  Explore/Guide/My Pets/Community are shells for now; Explore has a button into the existing place directory.
- **Drawer:** secondary menu (Profile, Favourites, Settings, About, Logout), opened from the Home
  menu button or by swiping on Home. Locked on other tabs so it never fights the bottom bar.
- **Home:** mint header, greeting with the logged-in user's first name, search pill (opens the place
  directory for now), stacked reminder deck (all active reminders nearest first, with page dots and
  a swipe hint; opens All reminders), emergency banner (opens Emergency), 4 quick actions and a
  sample tip. Sample content is labelled "Sample"; the tip is marked "Needs vet review".
- **Design system:** Fredoka (headings) + Nunito (body) fonts, mint/peach/navy palette in
  `values/colors.xml` (+ `values-night`), shared styles in `values/themes.xml`, new app icon and logo.
- **Dark mode:** separate night palette (deep navy background, teal surfaces, `pp_on_primary` /
  `pp_on_peach` ink colours so buttons and banners keep contrast).
- **Logos:** the original transparent logos are shown directly with no background tile, as designed.
  The launcher icon keeps a white background in both themes.
- **Settings** and **About** are now real screens instead of placeholder menu icons.
- **Honest labels:** Home's sample reminder, quick actions and tip keep their "Sample" and
  "Needs vet review" labels. Directory places now come from OpenStreetMap or users; a place with
  no phone/WhatsApp hides those buttons, and its details say the number is not listed.

## Stage 2: Firebase Auth, SQLite, SharedPreferences, sync and security rules
- **Firebase Auth:** email/password login, register and emailed password reset. Session
  (`SessionManager`) stores uid, name and email. After login `MainActivity` opens.
- **SharedPreferences (`data/local/AppPrefs`):** auto-detected city, Explore radius (5–30 km,
  5 km steps), saved place filters, onboarding flag and theme (System / Light / Dark). Theme is
  applied in `PawPointApp` before any screen is created.
- **SQLite v2 (`DBHelper`):** places gained `cloudId`, `updatedAt`, `ownerUid`, `source`; new tables
  `favourites`, `pets`, `reminders`, `expenses`, `checklist`. Version 1 databases are migrated on
  upgrade (the old local `users` table is dropped). There is no sample/demo account in SQLite.
- **Sync (`data/repo/SyncRepository`, `util/SyncPolicy`):** signed-in users get a `users/{uid}`
  profile and their own user-added places pushed/pulled from Firestore. Missing or newer remote
  rows update the phone; newer local edits are uploaded; OpenStreetMap rows never leave the phone.
  Database version 4 deletes the old fictional sample directory rows.
  Merge rule is last write wins on `updatedAt` (`SyncPolicy` is pure Java and unit tested).
- **Security rules (`firestore.rules`):** deny by default; users own their profile, pets,
  reminders and expenses; places/prices are signed-in read with creator-owned writes; posts,
  comments, likes and reports have one like and one report per user, counter changes of ±1 tied to
  the matching document, and a post hides at 3 reports. `vetVerified` can only be set in the
  Firebase console. Remember to publish these rules in the Firebase console.
- **Tests:** `util/SyncPolicyTest` covers sync merge rules, place sync eligibility and auth error
  code mapping.

## Stage 3: Explore, Overpass, places and reports
- **Explore (`fragment/ExploreFragment`, `fragment_explore.xml`):** the Places tab is live; the
  Prices tab is an honest placeholder because the price board arrives in Stage 8. Filter chips
  (All / Vets / Pet Shops / Shelters / 24 hours), search (name or address), sort by distance, name
  or rating, and manual refresh. Shows loading, offline, retry/error, informational and empty
  states. The OpenStreetMap attribution opens `openstreetmap.org/copyright`.
- **Data shown:** cached OpenStreetMap rows (labelled "OSM") around the city chosen in Settings
  and public user-added places from Firestore that belong to that city. Built-in fictional sample
  places were removed in SQLite v4. OSM ratings are never invented (rating 0 is hidden); when OSM
  has no phone or WhatsApp number the app hides those buttons instead of showing fake contacts.
  Settings offers a fixed list of supported cities with built-in city-centre coordinates
  (`CityCoords`), and Explore uses a 20 km radius around the chosen centre. `OverpassQuery` still
  has an area-name fallback for older callers, but gibberish can no longer be saved as a city.
- **Overpass + Retrofit + Gson:** `data/remote/OverpassApi` POSTs the Overpass QL as form field
  `data` to `https://overpass-api.de/api/interpreter` with a descriptive `User-Agent` and no API
  key. `OverpassClient` builds Retrofit; `OverpassResponse`/`OverpassElement` are Gson models;
  `OverpassMapper` converts elements to `Place` (node coordinates or `out center` for ways/relations).
- **Cache and SQLite v4 (`DBHelper`):** places gained `whatsapp`, `lat`, `lng`, `osm_id`, `city`.
  Existing databases migrate in `onUpgrade`; OSM rows are matched by `osm_id` so refreshing
  updates rows and keeps favourites. Version 4 removes fictional sample places and their
  favourites on upgrade, and new installs start with an empty directory table. Cached rows stay
  available offline. The cache refreshes after 24 hours, when the city changes, on Refresh, or
  on Retry (`SyncPolicy.shouldRefreshOsm`).
- **Cards and menus (`PlaceAdapter`):** Call, WhatsApp (saved WhatsApp number or phone, local
  `03...` converted to `923...` for `wa.me`), Directions (coordinates or name + address), and
  Favourite. Call/WhatsApp buttons and popup items are hidden when that contact is missing;
  Directions always stays. Three-dot popup: call, WhatsApp, directions, favourite, report wrong
  info. Long-press context menu: Edit / Delete only for the signed-in owner's own user-added
  places. Details use `PlaceDetailsDialog` and add "Phone/WhatsApp: not listed for this place."
  when both are missing. `PlacesFragment` (Vets / Shops / Shelters / Favourites / Emergency) uses
  the same adapter actions and ownership guards.
- **Green colour family + soft tags:** interactive controls stay green: active tabs/chips/buttons
  are teal, inactive ones are white, card actions use soft mint with readable `pp_mint_text`.
  Small badges have gentle accents (Vet = mint, Pet shop = peach, Shelter = rose, 24 hours = honey,
  OSM = sage) applied by `util/PlaceBadges`; no blue is used next to teal. Colours have light
  (`values/colors.xml`) and dark (`values-night/colors.xml`) values, and every drawable points at
  `@color/...`, so both themes stay consistent.
- **Own places and reports:** the add/edit dialog has an optional WhatsApp field
  (`PlaceDialog`). Other users' places are read-only. `SyncRepository` now pulls all public user
  places for discovery and still pushes/deletes only the signed-in user's own rows. Reports
  (`ReportDialog`, `PlaceReportRepository`) go to `placeReports/{uid}_{placeKey}` with a reason from
  a fixed list, so one user has one report per place and the owner reviews them in the console.
- **Security rules (`firestore.rules`):** Stage 3 place fields are optional in `validPlace` and
  latitude/longitude are range-checked. New `placeReports` rules allow a signed-in user to create
  or update only their own report id and fields, read only their own reports, and never delete.
  Publish the updated rules in the Firebase console before testing reports.
- **Postman:** `postman/PawPoint-Overpass.postman_collection.json` has Rawalpindi, Lahore and
  Islamabad POST queries plus a GET status check. Either use **Import → Files** and choose that
  JSON file, or make a request by hand:
  1. Method `POST`, URL `https://overpass-api.de/api/interpreter`.
  2. Header `User-Agent` = `PawPoint/1.0 (com.example.pawpoint; Android student project)`.
  3. Body → `x-www-form-urlencoded`, key `data`, value the Overpass query below, then Send.
  4. Expect JSON with an `elements` list.
  The URL field only takes a web address, not a local file path like
  `postman/PawPoint-Overpass.postman_collection.json`.
  Rawalpindi query:
  `[out:json][timeout:25];(nwr["amenity"="veterinary"](around:20000,33.5651,73.0169);nwr["amenity"="animal_shelter"](around:20000,33.5651,73.0169);nwr["shop"="pet"](around:20000,33.5651,73.0169););out center tags;`
- **Tests:** 54 local JUnit tests pass (including Overpass query building/mapping, filters,
  distances, WhatsApp numbers, contact availability, cache refresh, ownership and report ids).
  `OverpassQueryTest`, `OverpassMapperTest`, `PlaceFilterTest`, `GeoUtilsTest`,
  `PlaceReportRepositoryTest` and `SyncPolicyTest` are in `app/src/test`. Run
  `.\gradlew.bat testDebugUnitTest --console=plain`.

## Stage 4: Map, location, Emergency and WebView
- **Explore map/list:** the Places tab has a **Map / List** switch. The map uses the free
  **osmdroid 6.1.18** library with OpenStreetMap's standard tile layer through `util/OsmTileSource`;
  no map API key is needed. Pins are coloured by type (vet = teal + cross, shelter = navy + house,
  shop = peach + bag), and the user's own position has a separate pin. An app-specific tile cache
  (80-100 MB) is configured in `PawPointApp` with the same descriptive `User-Agent` as Overpass,
  and attribution stays visible and tappable on both the list footer and the map.
- **OSM tiles and the User-Agent:** osmdroid's built-in `TileSourceFactory.MAPNIK` source turns on
  user-agent normalisation, which ignores the configured string and sends
  `com.example.pawpoint/<version>` instead. OSM's tile servers block that generic package id with
  a 403 "Access blocked" tile. `OsmTileSource` uses the same official
  `https://tile.openstreetmap.org/` URL and the same limits (2 concurrent downloads, no bulk or
  preventive downloads) but without normalisation, so the meaningful
  `PawPoint/1.0 (com.example.pawpoint; Android student project)` User-Agent is sent. Its distinct
  cache name (`PawPointMapnik`) also avoids reusing blocked tiles cached under the old source. Both
  Explore and the pin picker use it.
- **Bottom card:** tapping a pin opens a card with the place name, address, distance, category,
  optional 24-hour and source tags, favourite toggle, Call, WhatsApp and Directions. Tapping the
  card opens full details; close or an empty-map tap hides it. Missing phone/WhatsApp controls stay
  hidden. Map/list mode, filters, device location and the selected place survive rotation.
- **Optional phone location:** `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION` are declared.
  After login, `MainActivity` prompts once for permission. If permission is already granted but
  the phone's location switch is off, the app explains why and offers **Open settings**
  (`Settings.ACTION_LOCATION_SOURCE_SETTINGS`). The locate buttons in Explore, Emergency and the
  pin picker use the permission only when needed. If permission was already granted and location
  is on, Explore tries one fresh fix quietly. Denied permission, location turned off or no fix
  falls back to the chosen city centre with a message. `LocationHelper` requests one fix, uses
  `getCurrentLocation` on Android 11+ and `requestSingleUpdate` on older versions, falls back to
  the best last-known location after 12 seconds, and supports approximate-only permission through
  the network provider. It does not return a cached fix while phone location is switched off.
  Distance and "Near you" labels update in Explore; Emergency uses the same origin.
- **Map pin picker:** `PlaceDialog` now has an optional **Pick on map** button. The dialog shows a
  small draggable OpenStreetMap with a fixed centre pin; confirming saves that centre's latitude
  and longitude on the user's own place (`0,0` means no pin). The picker starts at the existing
  pin, else a last-known location only when permission is already granted, else the detected city
  centre, else the map opens at Pakistan/country zoom. Cancelling leaves the old pin unchanged.
- **Emergency ordering:** `DBHelper.FILTER_EMERGENCY` returns saved vets, then `PlaceArea` keeps
  only vets with coordinates near the current origin (chosen city centre or phone location).
  `EmergencyOrder` (pure Java) puts 24-hour vets first, nearest first inside each group, missing
  coordinates last and name as the tie-breaker. The screen shows whether ordering is from the
  phone's location or the chosen city centre, hides the name/rating sort items, and reloads after
  `Use my location`. The top call button opens the dialer (`ACTION_DIAL`) for the first nearby vet
  in that order that has a usable saved phone number; if none has a phone it shows a message
  instead of inventing one. Empty state explains how to add/load vets. The banner notes that hours
  are user-reported.
- **Stage 4 follow-ups (city accuracy, prompt, empty state):**
  - **City validation:** Settings now uses a `Spinner` populated from
    `CityCoords.supportedCities()` (20 supported cities). `AppPrefs.getCity()`/`setCity()`
    normalise the name and fall back to Rawalpindi for old gibberish values. No free-text city
    can be saved.
  - **City-scoped places:** `PlaceArea` keeps Explore and the directory around the chosen city.
    OSM rows must match their cached city; user-added rows with pins must be within 25 km of the
    city centre; unpinned user rows use their saved city or a matching address. This stops Lahore
    user vets appearing when Rawalpindi is chosen, while Islamabad/Rawalpindi overlap still works.
    New user places save the chosen city, sync it as optional `city` in Firestore (the updated
    `firestore.rules` allows this field), and Emergency only lists vets near the current origin.
    Publish the updated Firestore rules before testing new user-place saves.
  - **Location after login:** `MainActivity` asks once (`location_prompt_done` in `AppPrefs`). If
    permission is granted but phone location is off, `UiUtils.showLocationSettingsDialog` offers
    to open `Settings.ACTION_LOCATION_SOURCE_SETTINGS`. `LocationHelper.isLocationEnabled` checks
    the phone switch before using location.
  - **Empty results:** when no places match, `ExploreFragment.updateViewMode()` hides both the
    list and map containers and shows only the empty state; the map never sits underneath it.
- **WebView (`WebViewActivity`, `activity_webview.xml`):** a reusable in-app page with a back
  arrow, progress bar and offline/generic/bad-URL error state with Retry. Only `http`/`https`
  addresses load inside it (checked by `WebAddress`); `tel`, `mailto` and `geo` links open their
  own apps and other schemes are blocked. JavaScript is enabled for real public pages, with no
  JavaScript bridge, file/content access or DOM storage; the WebView pauses/resumes with the
  screen, survives rotation and is destroyed cleanly. It opens the OpenStreetMap copyright page
  from the new **OpenStreetMap credits** card in About, and is ready for future welfare/owner
  sites without inventing URLs.
- **Tests:** run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
  **77 local JUnit tests pass** (13 suites, 0 failures). Stage 4 adds 12 tests:
  `EmergencyOrderTest` covers 24-hour priority, nearest ordering, missing pins, name ties, phone
  skipping and null safety; `WebAddressTest` covers allowed web URLs and rejected local/script/
  invalid schemes; `OsmTileSourceTest` checks the official tile URL, cache name, concurrency and
  no-bulk limits, and that user-agent normalisation is off so PawPoint's own UA is used. The
  Stage 4 follow-up adds 11 tests: `CityCoordsTest` (4 tests for the fixed city list, casing and
  rejecting gibberish) and `PlaceAreaTest` (7 tests for OSM city matching, user pin distance,
  Islamabad/Rawalpindi overlap, address fallback and Emergency near filtering). Phone UI flows
  still need testing on an attached device.

## Stage 5: live-location Explore, city detection and radius
- **Near me is the default:** Explore searches around the phone's real coordinates inside a
  radius of **5, 10, 15, 20, 25 or 30 km** (default 10 km, saved in `AppPrefs`).
  `OverpassQuery.buildAround` builds the coordinate query and clamps the radius safely to 5–30 km;
  `OverpassRepository` validates the fix and caches results by the active city label.
- **Faster, smoother location:** `LocationHelper` prefers the faster network provider (falling back
  to GPS), uses a 6-second timeout, and first sends the best last-known fix through the optional
  `Callback.onLocationPreview`. Explore fills the list/map from cache immediately, then glides to
  the fresh fix. Only the final fix updates the detected city or triggers an Overpass refresh.
- **Map motion and button feedback:** `centerMapOnOrigin` uses osmdroid
  `animateTo(..., MAP_ANIM_MS)` so centering glides instead of jumping. Locate and map controls
  bounce/scale with an overshoot spring and light haptic feedback when pressed; the toolbar
  my-location action pulses the matching on-screen button.
- **Smoother local search:** the search box debounces filtering by 160 ms, and map markers/lines
  are rebuilt only while the map is visible. Search is honestly a filter over the places already
  loaded for the active radius and city, not a global Overpass search. The hint says "Filter places
  in this area", and empty states mention the search text, radius and area; typing another supported
  city name points the user to that city in the Browse city spinner.
- **Automatic city detection:** a valid phone fix finds the closest of the 20 built-in city
  centres (`CityCoords.nearest/detectCity`) and saves it via `AppPrefs.detectCityFromLocation`.
  Explore and Emergency update it; **Settings is read-only** (the spinner is disabled and greyed).
  Home shows "City not detected" until a fix exists. The old manual Settings city is no longer
  read or saved.
- **Explore city browser:** a separate spinner offers **Near me** plus the supported cities.
  Browsing Lahore shows places around Lahore city centre without changing the detected city.
  Selecting Near me clears that browsing choice and uses the valid device fix. If there is no
  fix, Explore falls back to the detected city centre or shows a clear location-needed message.
- **One row pool, pure-Java filtering:** `DBHelper.getExplorePlaces()` returns cached OSM rows plus
  user rows for the active area. Near me uses `PlaceArea.filterByRadius` (pinned places only);
  city browsing/fallback uses `PlaceArea.filterForCityBrowse` (pinned places inside the radius
  around that centre, plus unpinned user rows belonging to that city). Search, category, 24-hour
  and sort rules then run through `PlaceFilter`.
- **Unpinned user places:** without coordinates a place cannot be checked against the phone
  radius, so it does not appear in Near me. New places remember the browsed city, else the
  detected city, and the save toast says to add a map pin to show the place in Near me. The map
  picker centres on the existing pin, a valid last-known fix when permission is already granted,
  the detected city centre, or opens at country zoom instead of guessing a city.
- **Map guides and state:** the map glides to the origin at a zoom for the chosen radius (13, 12,
  11.5, 11, 10.5 or 10), draws a user marker, a GPS accuracy circle from the reported accuracy,
  straight guide lines to each displayed pinned place, then place pins. The UI labels these as
  direction guides, not walking/driving routes. The notice sits at the bottom of the map outside
  the map controls and hides while a place card is open, so it never covers the locate button or
  attribution. The map can stay visible with zero places so the location button can show the user
  marker; the empty illustration is only for list mode. Rotation saves the browsed city,
  fix/accuracy, radius, filters, tab, mode and selected card. The map note text comes from
  resources and overlay colours have light/night values.
- **Directory, Emergency and Home:** directory tabs use the detected city and explain when none
  is detected yet. Emergency uses the device fix when available, otherwise the detected city
  centre, and shows an honest message if neither exists. Home displays the detected city.
- **Caching:** `SyncPolicy.exploreCacheKey` separates browsed/fallback city, rounded GPS
  coordinates (3 decimal places) and radius. `SyncPolicy.shouldRefreshOsm` refreshes when forced,
  when the key changes or after 24 hours. `OverpassQueryTest`, `CityCoordsTest`, `PlaceAreaTest`
  and `SyncPolicyTest` cover the new coordinate query, detection, radius/filter rules and keys.
- **Tests:** `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon` passes
  **83 local JUnit tests in 13 suites** with 0 failures. Stage 5 adds/updates 6 net tests
  (77 before), including the 5–30 km radius choices and 30 km Overpass clamp. Phone permission,
  preview/fresh location timing, map animations, button bounce, GPS/accuracy circles, overlay
  drawing, rotation, accessibility and light/dark rendering still need a physical-device check.

## Stage 6: My Pets, reminders, notifications, OCR and spending
- **My Pets:** the bottom `nav_pets` tab now opens `fragment/MyPetsFragment` instead of a shell.
  Owners add, edit, open and delete local pet profiles (`pets` table in SQLite). A profile has a
  name, optional breed and birth date, type, and optional photo. Photos are copied into app-private
  storage with `data/local/PhotoStore`; there is no gallery permission prompt. Without a photo the
  list/detail shows a bundled avatar for each pet type (dog, cat, bird, rabbit or other).
- **Pet details:** `PetDetailActivity` shows the pet header with Reminders and Spending tabs.
  Deleting a pet removes its reminders, expenses, pending work and owned photo, and cancels its
  notifications (`util/PetDeletion`). Local data is owner-scoped by the signed-in Firebase uid.
- **Reminders:** each pet can have vaccine or deworming reminders at **9:00 local time** on a
  chosen day, with optional details and repeat choices None, every 7, 30, 90 or 365 days. Lists
  cover loading, empty, error and offline states. Reminder dates block past days on save.
- **Notifications without exact alarms:** `notify/ReminderScheduler` uses WorkManager (no exact
  alarm permission). Each reminder has stable work tags; one-time reminders stay overdue until
  Done, while repeating reminders move to their next future date when they fire. Notifications
  have Done and Snooze 1 day actions (`ReminderActionReceiver`). Android 13+ requests
  `POST_NOTIFICATIONS`; if notifications are off, a note opens app notification settings. A
  `BootReceiver` restores pending future work after reboot, app update, clock or timezone changes.
- **Vaccine-card OCR:** `fragment/RemindersFragment` takes a photo through the system camera (with
  a temporary `FileProvider` cache file) or picks a gallery image, then reads it **on the phone**
  with bundled ML Kit text recognition. Before OCR, `PhotoStore` applies EXIF orientation rotation
  and decodes up to 2400 px; `VaccineCardParser` suggests dates from text patterns, accepts two-digit
  years with month names and fixes common O/0 and I/l OCR lookalikes in numeric dates.
  `util/OcrConfirmDialog` always asks the user to confirm a found date or choose another from a
  date picker labelled "Needs vet review"; `ReminderDialog` saves only when the user taps Save.
  OCR never auto-saves a reminder and never gives medical advice. If the image cannot be read, the
  error dialog also offers manual date entry. The reminder form notes that vaccine/deworming
  schedules need vet review.
- **Spending and budget:** `fragment/SpendingFragment` shows one pet's expenses for a selected
  month in PKR, with previous/next month arrows (next stops at the current month). The summary
  card shows total spent and the per-pet monthly budget saved in `AppPrefs`; progress clamps at
  100% and over-budget text uses `pp_error`. Expenses can be added, edited and deleted; dates
  cannot be in the future. Money parsing, totals and budget progress are unit-tested pure Java.
- **Swipe to delete:** expenses, reminders and pets can be swiped left; the row snaps back, then the
  existing confirmation dialog asks before deleting. Popup-menu delete still works too.
- **Home and all reminders:** the Home reminder card is a calm stacked deck of every active reminder
  across all pets, nearest due date first. The current page is full size, while the next card peeks
  on the right at 94% scale with a slight drop and fade. Each page has an "x of y" counter; a dot
  row (up to 6 dots in a sliding window) and a "Swipe for more" hint sit below it, with the hint
  hidden on the last page. Tapping a page or the empty card opens `AllRemindersActivity`, which
  lists every pet's reminders nearest first, keeps completed ones at the bottom, and opens that
  pet's details when tapped. When the phone's animator duration scale is off, the deck keeps the
  peek layout but skips the scale, fade and drop decoration. Add reminder and Scan card quick
  actions open a `PetPickerDialog` and route to that pet's detail screen, or go to My Pets when
  there are none. The Stage 1 sample reminder content and strings were removed; the tip remains
  clearly labelled Sample / Needs vet review.
- **Polish:** the pet dialog has extra bottom padding and a taller gallery/photo button row so the
  gallery button is not cut off; the bundled dog, cat, bird, rabbit and other avatars are used for
  the five pet types.
- **Local only for Stage 6:** pets, reminders, expenses, budgets and photos are not synced to
  Firestore/Storage in this stage. Existing Stage 2 `firestore.rules` already reserve owner-only
  paths for these collections if sync is added later.
- **Tests:** `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon` passes
  **112 local JUnit tests in 18 suites**, 0 failures. Stage 6 adds 24 tests in
  `ReminderRulesTest` (6), `VaccineCardParserTest` (9), `ExpenseRulesTest` (6) and `PetAgeTest`
  (3). These cover date rules, repeat/done/snooze math, OCR date suggestions, PKR parsing and
  budget math, month boundaries and birth-date age. The follow-up adds two parser tests for
  two-digit month-name years and OCR letter lookalikes, and the Home deck follow-up adds 5 tests
  in `ReminderDeckMathTest` for peek interpolation/clamping and dot-window placement. Notification
  delivery, permission flow, reboot restoration, camera/gallery, real OCR cards, photo cleanup,
  rotation, dark mode, swipe feel and the Home deck layout, snapping and visual spacing still need
  a physical-device check.

## Stage 7: Guide and rule-based plan
- **Guide tab (`fragment/GuideFragment`, `fragment_guide.xml`):** the bottom `nav_guide` tab now
  opens a real dashboard instead of a shell. It has a permanent general-guidance disclaimer and
  cards for the plan, quiz, shared first-week checklist, shared cost calculator, pet care guide
  and Pakistan tips. A later Stage 8 follow-up removed the per-pet dashboard tabs: the Guide
  dashboard now shows one generic guide, checklist and calculator total. The plan form still
  chooses a pet type and remembers the last built type in `AppPrefs`.
- **First-week checklist:** the shared Guide dashboard has 7 common tasks under
  `first_week:General:<item>` (`GuidePlanRules.sharedFirstWeekKeys`). A rule-based plan keeps 8
  items for its chosen pet type - the 7 common tasks plus one type-specific task (for example a
  dog ID tag, cat litter tray, bird cage or rabbit pen). Ticks save immediately in the existing
  SQLite `checklist` table (`DBHelper.getDoneChecklistKeys/setChecklistDone`), so the database
  stays at version 4. Plan-only ticks use `plan:<type>:<item>`. Reset asks for confirmation and
  clears only the shared Guide ticks (`first_week:General:*`) on the dashboard. Guide reloads
  ticks in `onResume`, so changes made in a plan are reflected when returning.
- **Cost calculator (`dialog/GuideCostDialogFragment`, `dialog_guide_cost.xml`):** six editable
  PKR lines (food, bedding/litter, vet fund, carrier/cage, bowls/toys and grooming/other) in one
  shared Guide scope (`GuidePlanRules.SHARED_COST_TYPE`, stored under `Other`). It starts from
  clearly labelled **Sample** amounts that are planning placeholders, not real shop prices.
  `GuidePlanRules.parseAmount` accepts whole amounts and up to two decimals from 0 to
  99,999,999.99; the dialog shows a live total, marks invalid fields with errors and blocks Save
  until all six are valid. Reset to Sample refills the fields but only changes saved values after
  Save. Saved amounts live in `AppPrefs`, survive rotation with unsaved edits, and are reused by
  every Guide plan estimate. The dialog is shown on `GuideFragment`'s child fragment manager so
  its `Listener` callback updates the Guide total after Save.
- **Guide content (`util/GuideContent`, Stage 7 strings in `strings.xml`):** one shared pet care
  guide with three short paragraphs (`guide_general_*`), plus four Pakistan tips (summer heat,
  power cuts, monsoon and emergency readiness). Health-related lines carry **Needs vet review**,
  and the screen states that this is general guidance, not a replacement for a vet.
- **Adoption readiness check (`AdoptionQuizActivity`, `activity_adoption_quiz.xml`):** four
  questions about budget, space, time and family support. Each answer scores 2 (most supportive),
  1 or 0; total 0-2 suggests preparing first, 3-5 is almost ready and 6-8 looks ready.
  `AdoptionQuizRules` is pure Java. Answers are required before showing a result, the result is
  supportive guidance rather than pass/fail, and answers plus the result card survive rotation.
  Nothing is sent to a server.
- **Rule-based plan (`GuidePlanActivity`, `activity_plan.xml`):** the form takes pet type, age in
  whole months (0-600), first-month budget above 0 and a city from the supported list, starting
  with the last built plan pet type and detected city (or the first supported city if none is
  detected). Building saves that pet type in `AppPrefs`, so reopening the plan starts with it.
  `GuidePlanRules.ageBand` groups ages as under 6 months, 6-11 months, 1-6 years and 7 years or
  older (rough planning groups, not health advice). Build validates the fields, then shows a
  summary, age group, first-month estimate using the shared saved calculator amounts, within/over
  budget text and a checklist of the first-week items plus an age prompt and budget review.
  Building is the only action that updates the result; editing the inputs leaves the shown plan
  alone until Build is tapped again, and form inputs plus the built plan survive rotation.
- **Nearby places in the plan:** after building, the plan shows up to 5 saved places around the
  chosen city centre within the saved Explore radius (5-30 km). `GuidePlanRules.nearbyPlaces`
  uses `PlaceArea.filterForCityBrowse`, puts pinned places first nearest-first, then unpinned
  city-matching user places, with name and id ties. Rows open the existing
  `PlaceDetailsDialog`. Cached rows appear immediately; with no network the exact offline note is
  shown while saved rows stay visible. **Refresh places** calls the existing
  `OverpassRepository.fetchAndCache` for the city centre and shared cache key
  (`SyncPolicy.exploreCacheKey`), and automatic checks reuse the 24-hour
  `SyncPolicy.shouldRefreshOsm` rule. Refresh is disabled while a request is running, stale
  callbacks are ignored, and no new permission or library is added.
- **Tests:** `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon` passes
  **130 local JUnit tests in 20 suites**, 0 failures. Stage 7 adds **18 tests in 2 new suites**:
  `GuidePlanRulesTest` (12) covers pet-type normalization, checklist keys, age bands, sample
  costs, strict money parsing, totals, budget comparisons, plain-amount formatting and nearby
  place filtering/sorting/limits; `AdoptionQuizRulesTest` (6) covers scoring, invalid/missing
  answers, score boundaries, result bands and option validation. Phone checks for the Guide
  dashboard, dialogs, quiz, plan, rotation, keyboard, dark mode and live online/offline refresh
  still need a physical device.

## Stage 8: Community and price board
- **Price board (`fragment/PriceBoardFragment`, `fragment_price_board.xml`, `AddPriceActivity`,
  `activity_add_price.xml`):** Explore's Prices tab now shows user-reported shop prices for the
  active Explore city (browsed city, detected city, or the phone's nearest supported city).
  Rows show price per kg first, sorted cheapest per kg, with item, brand, shop, city, weight,
  amount paid and report date. A report older than 60 days gets an **Old price** badge. No price
  appears without a valid date; future dates are blocked in the form and on read. All fields
  (item, brand, weight in kg, price in PKR, shop, date) are required. The add form validates
  positive numbers with up to 2 decimals, survives rotation, blocks offline saving, and reloads
  the board after saving. Only the report owner sees the delete button, with a confirmation
  dialog. While an Explore city is not known, the tab explains how to choose one.
- **Explore wiring (`ExploreFragment`, `MainActivity`, `HomeFragment`):** the Prices tab is a
  child fragment (`PriceBoardFragment`) inside `price_board_container`. It uses the same active
  Explore city; switching to Prices hides the Places radius, map/list switch and Places toolbar
  items (search is collapsed safely), while the city spinner stays available. Home's
  **Cheapest food** card opens Explore directly on the Prices tab.
- **Community feed (`fragment/CommunityFragment`, `fragment_community.xml`, `PostAdapter`):**
  the bottom Community tab now loads text-only posts from Firestore (`hidden == false`), with
  category tabs (All, Advice, Questions, Experiences, Adoption stories, Saved), pet-type and
  city filters, and manual **Refresh** in the toolbar. Feed filters run on the loaded posts.
  Each post card shows a colour-coded category tag (Advice sage, Questions honey, Experiences
  peach, Adoption stories rose), optional console-only **Vet verified** badge, username and city,
  text, pet tag, relative time, a clickable heart with like count and a three-dot menu
  (save/remove from saved, edit/delete own post, report). The heart fills rose when the signed-in
  user has liked the post. There is no separate save icon on cards. No email addresses are shown.
  A report asks for a reason; your own posts cannot be reported. The third report hides a post
  for everyone except its author. A floating `+` button opens the composer.
- **Feed likes:** `CommunityRepository.loadVisiblePosts` loads the signed-in user's like document
  for each visible post (direct per-post reads, no collection-group index) and returns the liked
  ids with the posts. Tapping a card heart updates the heart and count immediately, blocks a
  second tap while that toggle is in flight, and rolls back with a toast if the transaction
  fails. Like writes still require internet; offline reads keep cached posts and cached likes.
- **Own-post edit/delete:** only the author sees **Edit post** and **Delete post** in the feed
  card and detail overflow menus. Edit reuses `NewPostActivity` in edit mode with the post's
  category, pet type, city and text prefilled; saving calls `CommunityRepository.updatePost` and
  refreshes the feed/detail. Delete asks for confirmation, calls `CommunityRepository.deletePost`,
  removes the local saved id, and removes the card/finishes the detail screen. Hidden own posts
  can be deleted but not edited. Firestore deletes the post document only; nested comments,
  likes and reports are not recursively removed and become inaccessible orphan documents.
- **Local saved posts (`AppPrefs.getSavedPostIds/setPostSaved`):** saved post ids are stored only
  on the phone in SharedPreferences (`pawpoint_prefs`, key `saved_posts_<uid>`), not in Firestore,
  so they do not sync to another device and are lost if app data is cleared. The Saved tab shows
  only saved posts that are still visible; hidden saved posts stay out of the feed. No Profile
  shortcut was added; Saved remains in the Community feed tabs.
- **New post (`NewPostActivity`, `activity_new_post.xml`):** text-only composer (up to 1000
  characters) with category, pet type, city and health disclaimer marked **Needs vet review**.
  It explains posts are public and asks users not to share personal contact details or private
  medical information. Selections and draft text survive rotation; publishing needs internet and
  uses the signed-in profile name as the public username. The same activity is reused for editing
  an own post, with edit title/button copy and `updatePost` instead of `createPost`.
- **Post detail (`PostDetailActivity`, `activity_post_detail.xml`, `CommentAdapter`):** shows
  the full post with its coloured category tag, like count and a forum-style icon action row: heart
  (Like/Liked), bookmark (Save/Saved) and flag (Report). Active actions fill their icon and
  change label/tint; report is hidden when unavailable. The detail heart is also optimistic:
  it changes immediately, ignores repeat taps while busy, and rolls back on error. The toolbar
  overflow shows edit/delete for the author. Comments have a 200-comment limit,
  loading/empty/error states and Retry. The like action is disabled on hidden posts; the comment
  composer is hidden on hidden posts. Comment authors can delete their own comments after a
  confirmation. Offline reads use Firestore's cache and show an offline note; likes, reports,
  comments, edits, deletes, posts and price writes are blocked while offline with a clear message.
- **Shared Guide follow-up:** `GuidePlanRules.sharedFirstWeekKeys` adds the seven common tasks
  as `first_week:General:*`; `GuidePlanRules.SHARED_COST_TYPE` (`Other`) is the single cost
  calculator scope used by `GuideFragment` and `GuidePlanActivity`. Removed the pet-type
  `TabLayout` and per-type guide paragraphs from the Guide dashboard; generic shared copy lives
  in `guide_general_*` strings.
- **Security rules (`firestore.rules`):** Stage 8 rewrites `prices` and community rules:
  - `prices/{id}` accepts only the exact price fields; `ownerUid` matches the signed-in user,
    values are range-checked, `updatedAt == createdAt` on create, and only the owner can update
    or delete. Reads need sign-in.
  - `posts/{id}` accepts the exact post schema with no `commentCount`; only the author creates
    it with zero counters, `hidden == false` and `vetVerified == false`. An author may edit
    `text`, `category`, `petType` and `city` on a visible own post while counters, `hidden`,
    identity and `vetVerified` stay fixed (`authorEdit`). Otherwise the only updates allowed are
    +1/-1 `likeCount` paired with the user's like document, or +1 `reportCount` (max 3) paired
    with the user's report document and `hidden = reportCount >= 3`. Hidden posts are readable
    only by their author; the author can delete their own post.
  - `posts/{id}/likes/{uid}` allows only the matching uid to create or delete; the transaction
    must change the parent count by exactly one in the same commit. `reports/{uid}` is
    one-per-user, needs a 1-500 character reason, forbids reporting your own or hidden posts,
    and cannot be edited or deleted. `comments` allow signed-in reads only for visible posts or
    the post author, author-owned create within limits, and author-only delete. Orphan child
    documents under a deleted post are not removed by Firestore.
  - The Firebase console still bypasses rules, so **Vet verified** is set only there. Publish
    the updated `firestore.rules` in the Firebase console before testing Stage 8 on a phone.
- **Tests:** `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon` passes
  **149 local JUnit tests in 22 suites**, 0 failures. Stage 8 originally added **17 tests in 2
  new suites**: `PriceBoardRulesTest` (8) covers strict positive-number parsing, price per kg,
  future-date rejection, the 60-day old-badge boundary, missing/bad fields, cheapest-per-kg
  sorting with tie-breaking and text limits. `CommunityRulesTest` now has 10 tests and covers
  username cleaning/fallback, fixed categories and pet types, draft validation, text limits,
  report reasons, hiding at three reports, author-only edit/delete/comment rules, report
  restrictions and feed filtering/sorting/saved-post behavior. `GuidePlanRulesTest` now has 13
  tests, adding the seven shared Guide checklist keys.
- **Still needs a phone and Firebase console check:** republishing the rules, live
  create/read/update/delete against Firestore (including author edit/delete and like toggle),
  third-report hiding on the feed and author view, two-account like/report uniqueness, offline
  cache reads/writes, feed/detail optimistic like rollback, FAB placement, edit-form rotation,
  shared Guide layout/no tabs, rotation, dark mode, keyboard and small-screen layout. No emulator
  or live Firebase project was available during these local changes.

## Stage 9: motion, dark-mode audit and release APK
- **Heart pop:** `res/anim/heart_pop.xml` scales the like icon 1 → 1.3 → 1 over about 260 ms.
  `util/MotionUtils.popHeart(view)` runs it only when the phone's animator duration scale is
  above 0, so motion turns off with the system setting (DESIGN.md). The pop runs **on the
  tap itself** (feed: `PostAdapter.popLike` from `CommunityFragment.onToggleLike`;
  detail: `PostDetailActivity.toggleLike` right after `renderPost()`), so it never waits
  for the network. Firestore confirms the like in the background; if the write fails, the
  heart rolls back instead of celebrating. Liked hearts and like counts use their own
  lighter red, `@color/pp_heart` (`#DC2626`, night `#FF8A80`), so the rose tag ink stays
  unchanged. The feed rebinds one row with a payload (`PostAdapter.PAYLOAD_REBIND`), which
  makes RecyclerView skip its default cross-fade - otherwise the old row (old empty heart)
  was drawn over the popping one and looked like a cut through the heart.
- **Instant like sync (desired state):** the screen always shows the state the user last
  asked for (`likedIds` / `likedByMe`). A tap flips the heart immediately, then one
  background request per post makes the server match it: `CommunityRepository.setLike`
  runs an idempotent transaction decided by `util/LikeSyncRules` (CREATE / DELETE /
  NOOP / REJECT - NOOP writes nothing, because the security rules only allow a likeCount
  change of exactly +1/-1). Taps that land while a request is in flight are not blocked -
  when it finishes, `LikeSyncRules.needsResync` starts one follow-up request, so like,
  undo, undo-undo all feel instant. On an error the UI rolls back to the last
  server-confirmed state (`serverLiked` / `serverCount`) and shows the toast.
- **Cache-first loads:** `loadVisiblePosts`, `loadPost` and `loadComments` read in two
  phases - `Source.CACHE` first (paints in milliseconds from the local copy Firestore
  keeps of every write this phone has seen), then `Source.SERVER` when online (fresh
  truth; a server failure after a cache paint keeps the stale screen plus the offline
  banner instead of an error screen). A refresh that overlaps a like tap never overwrites
  it: `tappedSinceLoad`/`syncingIds` in the feed and `likeEdits`/`likeSyncing` in the
  detail screen mark posts whose local like state is newer than the read.
- **Button squish:** `res/animator/button_squish.xml` is a state-list animator (scale to
  0.94 while pressed for 120 ms, back to 1 over 160 ms on release - strengthened after
  phone testing found 0.96/90 ms too subtle) attached to `PawPoint.Button`,
  `PawPoint.Button.Material` and `PawPoint.Button.Outlined` in `values/themes.xml`, so every
  primary/soft/peach/outlined button gets the same press feedback. ObjectAnimators jump
  straight to their end values when the animator duration scale is 0, so the squish respects
  the system animation setting without extra code. Compact card actions
  (Call/WhatsApp/Directions) intentionally keep no animator.
- **Dark-mode audit:** every interactive and semantic colour goes through `@color/...` and has
  a night value in `values-night/colors.xml`. The only hardcoded hexes left are intentional:
  the always-dark splash brand screen (`activity_splash*.xml`, `bg_splash_*`), Google
  sign-in brand colours (`ic_google_g.xml`), white glyph icons and the launcher background.
  No Java code calls `Color.parseColor`. Light/dark/system is chosen in Settings and applied
  by `AppPrefs.setTheme` → `AppCompatDelegate.setDefaultNightMode`; actual rendering still
  needs a phone check.
- **Tests:** `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`
  passes **159 local JUnit tests in 24 suites**, 0 failures. Stage 9 adds `MotionUtilsTest`
  (2 tests: animations run when the animator duration scale is above 0 and stop when it is 0
  or negative) and `LikeSyncRulesTest` (8 tests: CREATE/DELETE/NOOP/REJECT decisions, count
  arithmetic clamped at 0, and the resync check). `lintDebug` passes with the same
  pre-existing warnings as before.
- **Release APK:** `.\gradlew.bat assembleRelease` builds a signed, R8-minified
  `app\build\outputs\apk\release\app-release.apk` (about 48.8 MB - ML Kit's bundled text
  model is the bulk of it).
  - **Signing:** the keystore is `keystore/pawpoint-release.jks`, ignored by `*.jks` in
    `.gitignore`. Credentials live only in `local.properties` (also gitignored) as
    `release.storeFile`, `release.keyAlias`, `release.storePassword`, `release.keyPassword`;
    `app/build.gradle.kts` reads them into the `release` signing config. The password was
    generated locally and is stored only in that file - never commit either file. If the
    entries are missing, the release build falls back to unsigned instead of failing.
  - **Minify:** `isMinifyEnabled = true` with `proguard-android-optimize.txt` plus
    `proguard-rules.pro`, which keeps `model/**` and `data/remote/**` (Gson maps the Overpass
    DTOs by reflection) and keeps line numbers so release crash reports show real source
    lines. Firestore mapping is manual (`CommunityRepository.parsePost`), so R8 cannot break
    it. Verify with `apksigner verify --print-certs app\build\outputs\apk\release\app-release.apk`.
- **Still needs a phone check:** heart pop and button squish with system animations both on
  and off (Settings → Accessibility → Remove animations), light/dark/system theme across every
  screen, and installing + running the signed release APK end to end (R8 runtime, Firebase
  login, Google Sign-In, reminders, OCR, price board, community, maps). Speed feel to verify
  on a real phone: like/undo reacts on the tap, the heart pops immediately, feed and detail
  paint from cache before the server answers, and a new/edited/deleted post shows right after
  returning to the screen. No emulator or device was available here; only local builds, 159
  unit tests and lint were run.

## Project structure
```
com.example.pawpoint
  PawPointApp, SplashActivity, LoginActivity, RegisterActivity, ForgotPasswordActivity,
  MainActivity (bottom tabs + drawer), ProfileActivity, PlacesActivity, FavouritesActivity,
  EmergencyActivity, SettingsActivity, AboutActivity, WebViewActivity, PetDetailActivity,
  AllRemindersActivity, AdoptionQuizActivity, GuidePlanActivity, AddPriceActivity,
  NewPostActivity, PostDetailActivity
  adapter/PlaceAdapter, PetAdapter, ReminderAdapter, ExpenseAdapter, AllReminderAdapter,
          HomeReminderAdapter, PriceReportAdapter, PostAdapter, CommentAdapter
  data/DBHelper, data/Place
  data/local/AppPrefs, PhotoStore
  data/remote/OverpassApi, OverpassClient, OverpassResponse, OverpassElement, OverpassCenter, OverpassMapper
  data/repo/AuthRepository, SyncRepository, OverpassRepository, PlaceReportRepository,
            PriceBoardRepository, CommunityRepository
  dialog/PetEditDialogFragment, GuideCostDialogFragment
  fragment/HomeFragment, ExploreFragment, PlacesFragment,
           MyPetsFragment, RemindersFragment, SpendingFragment, GuideFragment,
           PriceBoardFragment, CommunityFragment
  model/Pet, Reminder, Expense, ReminderWithPet, PriceReport, Post, Comment
  notify/NotificationHelper, ReminderScheduler, ReminderWorker, ReminderActionReceiver, BootReceiver
  util/SessionManager, Validators, UiUtils, PlaceActions, PlaceDialog, PlaceDetailsDialog,
       ReportDialog, AuthErrorMapper, SyncPolicy, CityCoords, PlaceArea, GeoUtils, NetworkUtils,
       OverpassQuery, PlaceFilter, PlaceBadges, EmergencyOrder, LocationHelper, WebAddress,
       OsmTileSource, PetFormat, PetDeletion, PetPickerDialog, ReminderDialog, ReminderRules,
       ReminderFormat, VaccineCardParser, OcrConfirmDialog, ExpenseDialog, BudgetDialog,
        ExpenseRules, MonthUtils, MoneyFormat, PetAge, PetAvatar, SwipeToDelete,
        ReminderDeckMath, GuidePlanRules, AdoptionQuizRules, GuideContent, PriceBoardRules,
        CommunityRules, CommunityFormat, CommunityReportDialog, MotionUtils
res/anim/heart_pop.xml, res/animator/button_squish.xml (Stage 9 motion)
keystore/pawpoint-release.jks (local only, gitignored) + signing keys in local.properties
postman/PawPoint-Overpass.postman_collection.json
```

## Note on data
There are no built-in fictional places in the directory. Explore shows real OpenStreetMap data
(around the live phone fix or a browsed city, cached locally) and user-added places from Firestore
for the active area. Many OSM places in Pakistan have no phone or WhatsApp number, so the app hides
those actions and does not invent numbers. Price reports and community posts come only from
signed-in users via Firestore; no prices, posts, comments or vets are invented by the app, and
health-related community copy is marked "Needs vet review". Saved community posts stay on the
phone in SharedPreferences. Home shows the owner's active reminders nearest first; the tip remains
clearly labelled "Sample" and "Needs vet review". Pet photos and Stage 6 data stay on the phone.
Firebase config (`app/google-services.json`) is owned by the app owner and is git-ignored; never
commit it.

## Planned (next stages)
`docs/STAGES.md` holds the stage list. All stages 0-9 are done (last: motion, dark-mode audit,
tests, README and the signed release APK). Before grading on a phone: publish the updated
`firestore.rules` in the Firebase console, run the Stage 8/9 phone checks listed above, and
rebuild the release APK with `.\gradlew.bat assembleRelease`.
