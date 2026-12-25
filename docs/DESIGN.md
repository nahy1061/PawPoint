# Design: cute, bubbly, clean
Original identity. References are inspiration only.

## Colours
primary #00B99A, primary-dark #008F7A, navy #102653, text #17243B, secondary text #667085, background #FFFDFA, surface #FFFFFF, mint #DDF4EE, border #E6EAE8.
Colour roles: teal/mint = primary and Vets; peach #FF9F6E (light #FFE1D6) = Pet shops and WhatsApp;
soft blue #087FAE (light #E3F2FA) = Shelters and Directions; warm sun #D99027 (light #FFF3D8) =
24-hour badges and ratings; error #D94B4B. Each role also has a soft pill, a bright button with
a darker bottom edge, and a readable text colour (for example `pp_mint_text` on soft mint, and
`pp_blue_text` on soft blue) in both light and night files.
Map pins: vets teal + cross, shelters navy + house, shops peach + bag.
Text on teal buttons is navy. Put colours in colors.xml, with a values-night set.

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
