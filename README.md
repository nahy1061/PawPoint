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

## Project structure
```
com.example.pawpoint
  PawPointApp, SplashActivity, LoginActivity, RegisterActivity, ForgotPasswordActivity,
  MainActivity (bottom tabs + drawer), ProfileActivity, PlacesActivity, FavouritesActivity,
  EmergencyActivity, SettingsActivity, AboutActivity
  adapter/PlaceAdapter
  data/DBHelper, data/Place
  data/local/AppPrefs
  data/repo/AuthRepository, data/repo/SyncRepository
  fragment/HomeFragment, ExploreFragment, PlaceholderFragment, PlacesFragment
  util/SessionManager, Validators, UiUtils, PlaceActions, PlaceDialog, AuthErrorMapper, SyncPolicy
```

## Note on data
The 15 places in the database are fictional sample data (names and phone numbers) used only for demonstration.
Sample rows are stored locally and are never uploaded to Firestore.
Firebase config (`app/google-services.json`) is owned by the app owner and is git-ignored; never commit it.

## Planned (next stages)
`docs/STAGES.md` holds the stage list (explore already exists; next: map, directory features,
image/text tools, pets, reminders, community and prices).
