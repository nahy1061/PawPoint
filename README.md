# PawPoint

Android app (Java + XML) to find vets, pet shops and shelters, built for Mobile Application Development coursework.
Package: `com.example.pawpoint` | minSdk 24 | targetSdk 36

## Assignment 2: common screens
| Screen | Class | Layout used |
|---|---|---|
| Splash (logo, then Login) | `SplashActivity` | ConstraintLayout |
| Login | `LoginActivity` | ConstraintLayout |
| Register (name, email, password, confirm) | `RegisterActivity` | LinearLayout |
| Forgot password (simulated recovery) | `ForgotPasswordActivity` | LinearLayout |
| Reset password (new + confirm) | `ResetPasswordActivity` | LinearLayout |
| Dashboard (module cards) | `MainActivity` | GridLayout (2 columns) |
| Profile + Logout | `ProfileActivity` | LinearLayout |

- Input validation: `util/Validators.java` (name, email, password rules, confirm match, phone).
- Accounts are stored locally in SQLite (passwords are stored as SHA-256 hashes, no backend).
- Resources: `strings.xml`, default colours in `values/colors.xml` and night-mode colours in `values-night/colors.xml`.
- Navigation uses explicit Intents between Activities.
- Demo account: `demo@pawpoint.com` / `Demo@123`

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
Login -> Register, Login -> Forgot password -> Reset password -> Login.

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
  `pp_on_peach` ink colours so buttons and banners keep contrast). The logo always sits on a white
  tile and the launcher icon background is white in both themes, so the blue in the logo stays visible.
- **Settings** and **About** are now real screens instead of placeholder menu icons.
- **Honest labels:** built-in directory rows show a "Sample" chip and sample details say they are
  not real places; opening hours are marked "user-reported".

## Project structure
```
com.example.pawpoint
  SplashActivity, LoginActivity, RegisterActivity, ForgotPasswordActivity,
  ResetPasswordActivity, MainActivity (bottom tabs + drawer), ProfileActivity,
  PlacesActivity, FavouritesActivity, EmergencyActivity, SettingsActivity, AboutActivity
  adapter/PlaceAdapter
  data/DBHelper, data/Place
  fragment/HomeFragment, ExploreFragment, PlaceholderFragment, PlacesFragment
  util/SessionManager, Validators, UiUtils, PlaceActions, PlaceDialog
```

## Note on data
The 15 places in the database are fictional sample data (names and phone numbers) used only for demonstration.

## Planned (Assignment 4)
Cloud sync, web service + Postman testing, WebView, map, reminders/notifications, OCR.
