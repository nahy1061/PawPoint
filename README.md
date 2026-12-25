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
Splash -> Login -> Dashboard (cards or drawer) -> Vets / Pet Shops / Shelters (tabs), Favourites, Emergency, Profile.
Login -> Register, Login -> Forgot password -> Reset password -> Login.

## Project structure
```
com.example.pawpoint
  SplashActivity, LoginActivity, RegisterActivity, ForgotPasswordActivity,
  ResetPasswordActivity, MainActivity (dashboard), ProfileActivity,
  PlacesActivity, FavouritesActivity, EmergencyActivity
  adapter/PlaceAdapter
  data/DBHelper, data/Place
  fragment/PlacesFragment
  util/SessionManager, Validators, UiUtils, PlaceActions, PlaceDialog
```

## Note on data
The 15 places in the database are fictional sample data (names and phone numbers) used only for demonstration.

## Planned (Assignment 4)
Cloud sync, web service + Postman testing, WebView, map, reminders/notifications, OCR.
