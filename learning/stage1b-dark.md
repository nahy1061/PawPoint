# Stage 1b learning notes: dark mode polish + white logo background

> Update after review: the white logo tile was removed from all in-app screens at the owner's
> request and the original transparent logo images are used directly again. The white launcher icon
> background was kept (and restored after a brief removal) because the owner wants it always white.
> The dark-mode palette and ink-colour fixes from this stage are kept. The white-tile notes below are
> only history.

## What this change did
- Reworked `values-night/colors.xml` so dark-mode layers are clearly separated:
  background `#0B101F` < surface `#131B30` < mint surface `#17332F`.
- Added two "ink" colour tokens: `pp_on_primary` (text on teal buttons) and `pp_on_peach` (text on the peach banner/card).
- Pointed theme slots (`colorOnPrimary`, `colorOnSecondary`, `colorOnTertiary`) and button styles at those tokens so button text stays dark on bright surfaces in both themes.
- Fixed the emergency banner and profile avatar text colours for dark mode.
- Put a white tile (`drawable/bg_logo_white.xml`) behind the logo everywhere (splash, login, register, about, Home, drawer header, Explore/placeholder/empty states) so the blue part of the logo never disappears on a dark background.
- Made the launcher icon background always white: adaptive icon uses `@color/white`, legacy PNGs regenerated on white.

## Concepts used
| Concept | Where | Why |
|---|---|---|
| Design tokens ("on-colour") | `pp_on_primary`, `pp_on_peach` in `colors.xml` + `values-night/colors.xml` | One name for "ink on teal" and "ink on peach" so text contrast stays right even when surfaces get lighter in dark mode. |
| Light/dark resource qualifiers | `values/colors.xml` vs `values-night/colors.xml` | Same colour name, two files. Android picks `values-night` at runtime. |
| Style-only colour overrides | `activity_emergency.xml`, `fragment_home.xml` (`android:textColor="@color/pp_on_peach"`) | A style (`PawPoint.CardTitle`) is a starting point; a layout can override one attribute when the background is special (peach needs dark text). |
| White "always" colour | `bg_logo_white.xml` uses `#FFFFFF` directly, not `@color/pp_surface` | `@color/pp_surface` turns dark in night mode. A literal white is the only way to say "white no matter what". |
| Adaptive icon layers | `mipmap-anydpi-v26/ic_launcher.xml` (`background` + `foreground`) | Android 8+ builds the launcher icon from two layers; background was `@color/pp_icon_background` which changed to black at night, now it is `@color/white`. |
| Legacy launcher icons | `mipmap-*dpi/ic_launcher*.png` | Older Android versions (and some launchers) ignore adaptive icons, so the PNGs must match the white background too. |

## Why the logo needed a white tile
`logo_mark.png` and `logo_wordmark.png` have transparent backgrounds. On light screens the blue logo sits on a light surface and is easy to see. On dark mode surfaces the blue blends into the navy background, so only the seagreen part stayed visible. Wrapping the logo in a fixed white shape keeps the whole logo readable in both themes, without editing or recolouring the original PNG files (design rule: do not redraw the logo).

## Small exercises (try them yourself)
1. Open `values-night/colors.xml`, change `pp_background` to `#000000`, run the app in dark mode, and see which layer looks different from the cards. Change it back.
2. Remove `android:background="@drawable/bg_logo_white"` from the Home logo in `fragment_home.xml`, run in dark mode, and look at the blue part of the paw. Why does it disappear?
3. In `values-night/colors.xml`, change `pp_on_primary` from `#04231F` to `#FFFFFF` and check the Login button in dark mode. Is the text easy to read? Explain why in one sentence.
