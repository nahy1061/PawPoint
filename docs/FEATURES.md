# Features and "done when"

## Accounts
Splash, register, login, forgot password (emailed reset link), profile, logout.
Done: session survives restart; bad input shows a field error.

## Home
Next reminder, emergency vet banner, 2x2 quick-action grid (Add reminder, Scan vaccine card, Cheapest food, Adoption check), tip of the day.
Done: each tile opens the right screen; empty states when there is no data.

## Explore: places
One list and map for vets, shelters, pet/food shops and toy shops. Filter chips, 24-hour filter, search, sort by distance.
Card: Call, WhatsApp, Directions, Favourite. Users add/edit/delete their own places and report wrong ones.
Done: works with location denied (city chosen manually); cached list shows offline.

## Explore: price board
Users report item, brand, weight, price, shop, date. List shows price per kg, cheapest first, with report date.
Done: no price is shown without a date; reports older than 60 days are marked "old".

## Emergency
Nearest vets, 24-hour first, one-tap dialler (ACTION_DIAL, no call permission).
Hours are labelled "user-reported".

## Guide
Adoption readiness quiz (budget, space, time, family), one shared pet care guide, shared first-week checklist (saved), shared first-month cost calculator (user can edit every amount), Pakistan tips such as summer heat.
Rule-based plan: pet type + age + budget + city gives a checklist, estimate using the shared cost calculator and nearby places.
Done: works offline; Guide has no pet-type tabs.

## My Pets
Profiles, vaccine/deworming reminders, scan vaccine card (OCR, user confirms the date), monthly spending tracker against a budget.
Done: notification fires; reminders are restored after reboot.

## Community (text only)
Categories: Advice, Questions, Experiences, Adoption stories. Pet-type and city tags. Like from cards or detail, comment, save, report. Authors can edit or delete their own posts.
Show username only. No selling. A post with 3 reports is hidden; the owner reviews it in the Firebase console.
"Vet verified" badge is set only from the console. Saved posts stay on this phone; the Saved tab is in Community.
