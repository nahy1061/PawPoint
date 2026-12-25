# Stage 1 learning notes

## What this stage did
- Added the PawPoint look: Fredoka + Nunito fonts, mint/peach/navy palette, shared styles in `themes.xml`.
- Added the real logo and new launcher icon.
- Rebuilt `MainActivity` as a shell: 5-tab bottom navigation hosting fragments, plus a secondary drawer.
- Built the Home screen (greeting, sample reminder, emergency banner, quick actions, sample tip).
- Added Explore (shell), Guide / Community / My Pets (placeholder fragments), Settings and About screens.
- Applied the new look to existing screens and added honest labels ("Sample", "user-reported", "Needs vet review").

## Concepts used
| Concept | Where | Why |
|---|---|---|
| Theme + style inheritance | `res/values/themes.xml` (`PawPoint.*`) | Write button/card/text styles once and reuse them, so every screen matches. Dotted names need a parent style (that is why `PawPoint.Card` and `PawPoint.Chip` exist). |
| Colour resources + night mode | `res/values/colors.xml`, `res/values-night/colors.xml` | Same names, different values in dark mode; Android picks the right file. |
| Font resources | `res/font/fredoka.xml`, `nunito.xml` | XML "font families" group weights (medium/bold) so `fontFamily` works in styles. |
| Vector drawables | `res/drawable/ic_*.xml`, `bg_*.xml` | Small icons/backgrounds described in XML, sharp at every screen size. A `<selector>` (`color/nav_item_color.xml`) picks a colour based on state (selected/not). |
| Fragments | `fragment/HomeFragment.java`, `ExploreFragment.java`, `PlaceholderFragment.java` | A fragment is a reusable piece of UI with its own layout; `MainActivity` swaps them in `fragment_container`. |
| Bottom navigation | `activity_main.xml`, `menu/menu_bottom_nav.xml`, `MainActivity.showTab()` | Lets the user move between the 5 main sections with one tap. |
| Navigation drawer | `DrawerLayout` + `NavigationView`, `menu/menu_drawer.xml` | Secondary menu (Profile, Favourites, Settings, About, Logout); locked on non-Home tabs so it does not fight the bottom bar. |
| Resource qualifiers / density | `drawable-nodpi/`, `mipmap-*dpi/` | `nodpi` means "do not scale"; `mipmap-*dpi` gives one launcher icon size per screen density. |
| Back handling | `MainActivity.onBackPressed()` | Android 13+ uses `OnBackPressedDispatcher`; back closes the drawer first, then goes Home, then exits. |
| Honest sample data | `item_place.xml` (`tv_sample`), `PlacesFragment`, `strings.xml` | Rules say sample data must say "Sample" and health text "Needs vet review". |

## Why some choices were made
- **One activity, many fragments for the tabs.** The bottom bar stays still while the middle changes. Sub-screens (Profile, Places, Emergency...) stay as separate activities with their own toolbar and back button, which matches the mockups.
- **`AppCompatButton` for pill buttons.** Material buttons ignore `android:background` (they draw their own shape). A normal AppCompat button lets us use our `bg_btn_*.xml` drawables to get the thick coloured bottom edge from the design.
- **Explore has an "Open place directory" button.** The old Vets/Shops/Shelters feature still works; the button keeps it reachable until Stage 3 builds the real Explore screen.
- **Home search opens the place directory for now.** The fake/placeholder search would be misleading, so it reuses a real working screen instead.

## Small exercises (try them yourself)
1. Open `res/values/themes.xml`, change `PawPoint.Button`'s `android:textSize` to `18sp`, run the app, and look at the Login button. Undo it afterwards.
2. Add a new string `home_prompt_extra` to `values/strings.xml` and show it in `fragment_home.xml` under the prompt. Which file did you have to change? (Hint: only XML, no Java needed.)
3. In `HomeFragment.java`, change the fallback name in `firstName()` from `"friend"` to your own name, then log out and look at the Home greeting. Why do you not see it while logged in?
