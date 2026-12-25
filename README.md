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
  directory for now), sample reminder card, emergency banner (opens Emergency), 4 quick actions and
  a sample tip. Sample content is labelled "Sample"; the tip is marked "Needs vet review".
- **Design system:** Fredoka (headings) + Nunito (body) fonts, mint/peach/navy palette in
  `values/colors.xml` (+ `values-night`), shared styles in `values/themes.xml`, new app icon and logo.
- **Dark mode:** separate night palette (deep navy background, teal surfaces, `pp_on_primary` /
  `pp_on_peach` ink colours so buttons and banners keep contrast).
- **Logos:** the original transparent logos are shown directly with no background tile, as designed.
  The launcher icon keeps a white background in both themes.
- **Settings** and **About** are now real screens instead of placeholder menu icons.
- **Honest labels:** built-in directory rows show a "Sample" chip and sample details say they are
  not real places; opening hours are marked "user-reported".

## Stage 2: Firebase Auth, SQLite, SharedPreferences, sync and security rules
- **Firebase Auth:** email/password login, register and emailed password reset. Session
  (`SessionManager`) stores uid, name and email. After login `MainActivity` opens.
- **SharedPreferences (`data/local/AppPrefs`):** city, saved place filters, onboarding flag and
  theme (System / Light / Dark). Theme is applied in `PawPointApp` before any screen is created.
- **SQLite v2 (`DBHelper`):** places gained `cloudId`, `updatedAt`, `ownerUid`, `source`; new tables
  `favourites`, `pets`, `reminders`, `expenses`, `checklist`. Version 1 databases are migrated on
  upgrade (the old local `users` table is dropped). There is no sample/demo account in SQLite.
- **Sync (`data/repo/SyncRepository`, `util/SyncPolicy`):** signed-in users get a `users/{uid}`
  profile and their own user-added places pushed/pulled from Firestore. Missing or newer remote
  rows update the phone; newer local edits are uploaded; sample rows never leave the phone.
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
  Prices tab is an honest placeholder because the price board arrives in Stage 7. Filter chips
  (All / Vets / Pet Shops / Shelters / 24 hours), search (name or address), sort by distance, name
  or rating, and manual refresh. Shows loading, offline, retry/error, informational and empty
  states. The OpenStreetMap attribution opens `openstreetmap.org/copyright`.
- **Data shown:** fictional sample rows (labelled "Sample"), cached OpenStreetMap rows (labelled
  "OSM") around the city chosen in Settings, and public user-added places from Firestore. OSM
  ratings are never invented (rating 0 is hidden); missing phones stay empty. Known major cities
  use a 20 km radius around built-in city-centre coordinates (`CityCoords`); other city names use
  an Overpass area-name fallback (`OverpassQuery`).
- **Overpass + Retrofit + Gson:** `data/remote/OverpassApi` POSTs the Overpass QL as form field
  `data` to `https://overpass-api.de/api/interpreter` with a descriptive `User-Agent` and no API
  key. `OverpassClient` builds Retrofit; `OverpassResponse`/`OverpassElement` are Gson models;
  `OverpassMapper` converts elements to `Place` (node coordinates or `out center` for ways/relations).
- **Cache and SQLite v3 (`DBHelper`):** places gained `whatsapp`, `lat`, `lng`, `osm_id`, `city`.
  Existing databases migrate in `onUpgrade`; OSM rows are matched by `osm_id` so refreshing
  updates rows and keeps favourites. Cached rows stay available offline. The cache refreshes after
  24 hours, when the city changes, on Refresh, or on Retry (`SyncPolicy.shouldRefreshOsm`).
- **Cards and menus (`PlaceAdapter`):** Call, WhatsApp (saved WhatsApp number or phone, local
  `03...` converted to `923...` for `wa.me`), Directions (coordinates or name + address), and
  Favourite. Three-dot popup: call, WhatsApp, directions, favourite, report wrong info. Long-press
  context menu: Edit / Delete only for the signed-in owner's own user-added places. Details use
  `PlaceDetailsDialog`. `PlacesFragment` (Vets / Shops / Shelters / Favourites / Emergency) uses
  the same adapter actions and ownership guards.
- **Own places and reports:** the add/edit dialog has an optional WhatsApp field
  (`PlaceDialog`). Other users' places are read-only. `SyncRepository` now pulls all public user
  places for discovery and still pushes/deletes only the signed-in user's own rows. Reports
  (`ReportDialog`, `PlaceReportRepository`) go to `placeReports/{uid}_{placeKey}` with a reason from
  a fixed list, so one user has one report per place and the owner reviews them in the console.
- **Security rules (`firestore.rules`):** Stage 3 place fields are optional in `validPlace` and
  latitude/longitude are range-checked. New `placeReports` rules allow a signed-in user to create
  or update only their own report id and fields, read only their own reports, and never delete.
  Publish the updated rules in the Firebase console before testing reports.
- **Postman:** import `postman/PawPoint-Overpass.postman_collection.json` to test Overpass without
  the app (Rawalpindi, Lahore and Islamabad POST queries, plus a GET status check).
- **Tests:** `OverpassQueryTest`, `OverpassMapperTest`, `PlaceFilterTest`, `GeoUtilsTest`,
  `PlaceReportRepositoryTest` and extra `SyncPolicyTest` cases cover query building, JSON mapping,
  filtering/sorting, distances, WhatsApp numbers, cache refresh, ownership and report ids.
  Run `.\gradlew.bat testDebugUnitTest --console=plain`.

## Project structure
```
com.example.pawpoint
  PawPointApp, SplashActivity, LoginActivity, RegisterActivity, ForgotPasswordActivity,
  MainActivity (bottom tabs + drawer), ProfileActivity, PlacesActivity, FavouritesActivity,
  EmergencyActivity, SettingsActivity, AboutActivity
  adapter/PlaceAdapter
  data/DBHelper, data/Place
  data/local/AppPrefs
  data/remote/OverpassApi, OverpassClient, OverpassResponse, OverpassElement, OverpassCenter, OverpassMapper
  data/repo/AuthRepository, SyncRepository, OverpassRepository, PlaceReportRepository
  fragment/HomeFragment, ExploreFragment, PlaceholderFragment, PlacesFragment
  util/SessionManager, Validators, UiUtils, PlaceActions, PlaceDialog, PlaceDetailsDialog,
       ReportDialog, AuthErrorMapper, SyncPolicy, CityCoords, GeoUtils, NetworkUtils,
       OverpassQuery, PlaceFilter
postman/PawPoint-Overpass.postman_collection.json
```

## Note on data
The 15 places in the database are fictional sample data (names and phone numbers) used only for demonstration.
Sample rows are stored locally and are never uploaded to Firestore.
Firebase config (`app/google-services.json`) is owned by the app owner and is git-ignored; never commit it.

## Planned (next stages)
`docs/STAGES.md` holds the stage list (Stages 0-3 are done; next: Stage 4 map, location, bottom
card, Emergency and WebView; later directory features, OCR, pets, reminders, community and prices).
