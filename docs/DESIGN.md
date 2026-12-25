# Design: cute, bubbly, clean
Original identity. References are inspiration only.

## Colours
primary #00B99A, primary-dark #008F7A, navy #102653, text #17243B, secondary text #667085, background #FFFDFA, surface #FFFFFF, mint #DDF4EE, border #E6EAE8.
Colour rule: interactive elements stay inside the green family. Teal (`pp_primary`) is for
active tabs/chips/primary buttons; white pills are inactive; soft mint (`pp_surface_mint` /
`pp_mint_edge`) with `pp_mint_text` is for card actions and icons. Do not add a second strong
cool hue (for example blue) next to the teal in Explore, because the two fight each other in
light mode. Small tags may use gentle warm/green accents: Vet = mint, Pet shop = peach,
Shelter = rose, 24 hours = honey, OSM = sage (Sample rows = peach). Each tag has a matching
readable ink in `colors.xml` and `values-night/colors.xml`. The existing peach accent on Home
and warm star for ratings are separate from Explore and can stay. Error stays #D94B4B.
Map pins: vets teal + cross, shelters navy + house, shops peach + bag.
Text on teal buttons is navy. Put colours in colors.xml, with a values-night set; drawables
reference `@color/...` so light and dark switch together.

## Shape and type
Headings Fredoka, body Nunito (both free, bundled). Cards 24dp radius, buttons fully round
with a thicker bottom edge. Touch targets at least 48dp. Screen padding 16-20dp.

## Brand images
No animal illustrations or mascots. Use the PawPoint logo files: wordmark on splash, login and register;
paw-pin mark on Home header, empty states, loader and launcher icon. Do not redraw or recolour the logo.
Pet profiles and reminders show the owner's photo; without one, design/logo/avatar_dog.png or avatar_cat.png beside the pet's name (initial for other pet types).

## Motion (small and few)
Button squish, map pin bounce, heart pop, logo pulse while loading, confetti on a finished task.
Turn off when system animations are disabled.

## Mockups
design/*.png are style references with sample data, not exact layouts.
Button labels stay on one line. The bottom bar is identical on every screen; only the active item changes.
