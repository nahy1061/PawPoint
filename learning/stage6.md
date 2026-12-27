# Stage 6 learning notes: My Pets, reminders, notifications, OCR, spending and polish

## What this stage does
- **My Pets** is now a real bottom tab (`MyPetsFragment`) instead of a placeholder. Owners add,
  edit, open and delete local pet profiles. A profile stores name, optional breed/birth date,
  type and optional photo.
- **Pet photos** are copied into app-private storage. Gallery picking needs no storage permission;
  the system camera writes a temporary cache file shared through a `FileProvider`, so no camera
  permission is needed either. Without a photo, pet cards show the bundled avatar for that type
  (dog, cat, bird, rabbit or other). The pet dialog has extra bottom padding and a 52dp photo
  button row so the gallery button is not clipped.
- **Pet details** (`PetDetailActivity`) has Reminders and Spending tabs and a delete action.
  Deleting a pet removes its reminders, expenses, pending reminder work, notifications and its
  owned photo. The pet/reminder/expense rows are always filtered by the signed-in `uid`.
- **Home** shows a calm stacked deck of every active reminder across all pets, nearest due date
  first. The current page is full size; the next card peeks on the right, slightly smaller, lower
  and fainter. Each page has an "x of y" counter. Below the deck, dots (up to 6, sliding in a
  window) show the position and a "Swipe for more" hint hides on the last page. When the phone's
  animator duration scale is off, the scale/fade/drop decoration is skipped. If there are no
  active reminders it shows a friendly empty card. Pressing a page or the empty card opens the new
  `AllRemindersActivity`, which lists all of the owner's reminders from all pets nearest first
  (completed ones last); tapping a row opens that pet. Add reminder and Scan card quick actions
  first open a pet picker, then go to that pet's Reminders tab. If there are no pets, they send
  the user to My Pets. The Stage 1 sample reminder and its strings are gone; the tip is still
  marked Sample / Needs vet review.
- **Reminders** are vaccine or deworming entries with optional details, a local date at **9:00 AM**,
  and repeat choices of none, 7, 30, 90 or 365 days. Past dates cannot be saved. The list has
  loading, empty, error and offline states, plus Done and edit/delete actions.
- **Notifications** use WorkManager, not exact alarms. A one-time reminder stays overdue until the
  user marks it Done. A repeating reminder moves to its next future date when its notification
  fires. Notifications have **Done** and **Snooze 1 day** buttons. Android 13+ asks for
  `POST_NOTIFICATIONS`; if notifications are off, a note in Reminders opens the settings needed
  to allow them. `BootReceiver` restores pending future work after reboot, app update, clock or
  timezone changes.
- **Vaccine-card OCR** uses bundled ML Kit on the phone, so it works offline. The user takes a
  photo or chooses an image; `PhotoStore` reads the EXIF orientation, rotates the bitmap upright
  and decodes up to 2400 px before ML Kit reads the text. `VaccineCardParser` suggests dates,
  handles two-digit years with month names and fixes common OCR letter lookalikes (O/o as 0 and
  I/l as 1) in numeric dates. A confirmation dialog always asks the user to choose/check a date
  first, labelled "Needs vet review". Only after that does `ReminderDialog` open and let the user
  save. If the image cannot be read, the error dialog also offers manual date entry. OCR never
  auto-saves and never gives medical advice.
- **Spending** shows one pet's month in PKR. Previous/next arrows move between months, but next
  stops at the current month. A summary card shows total spent and the per-pet monthly budget
  stored in `AppPrefs`; progress stops at 100% and over-budget text turns to the error colour.
  Users add, edit and delete expenses, and expense dates cannot be in the future. Left-swiping an
  expense, reminder or pet row starts the same delete confirmation; the row snaps back while the
  dialog asks, and popup-menu delete still works.
- **Local-first:** Stage 6 does not sync pets, reminders, expenses, budgets or photos to Firebase.
  SQLite stays at version 4 because the `pets`, `reminders` and `expenses` tables already existed;
  this stage adds their CRUD methods.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| Owner-scoped SQLite and cascade delete | `data/DBHelper.java` (`getPets`, `getPet`, `deletePet`, reminder/expense methods), `util/PetDeletion.java` | Every query and update includes `owner_uid`, so one account cannot read or change another account's pets. `deletePet` uses a transaction to remove the pet and its reminders/expenses together. `PetDeletion` first cancels reminder work and notifications, then deletes the photo. |
| Dialog fragments and Fragment Result API | `dialog/PetEditDialogFragment.java`, `fragment/MyPetsFragment.java`, `PetDetailActivity.java` | My Pets shows the dialog on `getChildFragmentManager()`, so it listens there with `getChildFragmentManager().setFragmentResultListener(...)`. Pet details shows it on `getSupportFragmentManager()` and listens there. The listener manager must match the one that showed the dialog. |
| Temporary camera files with `FileProvider` | `data/local/PhotoStore.java`, `res/xml/file_paths.xml`, `AndroidManifest.xml`, `PetEditDialogFragment.java`, `RemindersFragment.java` | The camera app cannot open a private `file://` path. `FileProvider` turns a cache file under `cache/camera/` into a temporary `content://` URI with permission for the camera app. Gallery/camera data is then copied into `files/pet_photos/` first so no long-term permission is needed. |
| Safe photo ownership and cleanup | `PhotoStore.importFromUri`, `loadFromPath`, `deleteOwnedPhoto`, `PetEditDialogFragment.applyImportedPhoto`, `onDismiss`, `save` | A new pet photo is "pending" until Save. Cancel deletes only the new pending copy; the old saved photo stays. Editing to a new photo deletes the old saved photo only after the database save succeeds. `deleteOwnedPhoto` checks the canonical path stays inside the app's `pet_photos` folder, so a bad string cannot delete arbitrary files. Images are sampled/downscaled to save memory. |
| Day-level reminder rules | `util/ReminderRules.java` (`normalizeRepeatDays`, `atNineAm`, `daysUntil`, `nextOccurrence`, `markDone`, `snoozeOneDay`) | Dates are local calendar days at 9:00 AM, not UTC timestamps. Only the five repeat choices are accepted. `nextOccurrence` keeps adding repeat days until the result is after `now`. `markDone` finishes one-time reminders but advances repeating ones. `snoozeOneDay` starts from the later of `now` or the due date, then adds one calendar day. |
| WorkManager scheduling without exact alarms | `notify/ReminderScheduler.java`, `notify/ReminderWorker.java` | WorkManager is free, survives app restarts and does not need exact-alarm permission. Each reminder has a stable tag used to cancel old work. Unique work names include both reminder id and due date. Editing uses `REPLACE`; advancing a repeating reminder uses `KEEP` so a running worker does not duplicate itself. The worker discards stale jobs whose stored occurrence no longer matches the DB due date. |
| Broadcast receivers and safe `PendingIntent`s | `notify/NotificationHelper.java`, `notify/ReminderActionReceiver.java`, `notify/BootReceiver.java`, manifest | Tapping a notification opens `PetDetailActivity`; Done/Snooze send private broadcasts with the reminder id and original occurrence. `PendingIntent.FLAG_IMMUTABLE` stops other apps changing the intent. The action receiver is not exported. `BootReceiver` listens only for boot, package replaced, time and timezone changes, then calls `restoreUpcoming` (`KEEP`, so existing work is not duplicated). |
| Notification channel and runtime permission | `PawPointApp.onCreate`, `NotificationHelper.createChannel/canNotify`, `RemindersFragment.requestNotifications` | Android 8+ needs a channel before posting notifications; creating it early in `Application` is safe. Android 13+ also needs runtime `POST_NOTIFICATIONS`. If that permission is denied, the fragment requests it; if notifications are disabled in settings, it opens app notification settings instead. The app still saves reminders when notifications are off. |
| Offline OCR with a human checkpoint | `RemindersFragment.recognizeFromUri/startOcr/handleScanText`, `PhotoStore.loadFromUri`, `VaccineCardParser.findDates`, `OcrConfirmDialog`, `ReminderDialog` | ML Kit reads text locally. `PhotoStore` rotates using EXIF orientation before OCR and decodes at up to 2400 px. The parser only finds date patterns (ISO, day/month/year, month names) and checks real calendar dates; it does not decide the vaccine schedule. `OcrConfirmDialog` shows suggested dates plus "Choose another date" and "Needs vet review". The reminder is not saved until the user continues and taps Save in `ReminderDialog`. |
| OCR preprocessing and lookalike fixes | `PhotoStore.readFileOrientation/readUriOrientation/applyOrientation`, `VaccineCardParser.findDates/parseYear` | Camera photos often store pixels sideways with an EXIF rotation flag; applying it before ML Kit makes card text horizontal. OCR often reads 0 as O and 1 as I/l, so the parser normalizes those letters only for numeric date matching while keeping month-name matching on the original text. `parseYear` turns two-digit years into 2000s for both numeric and month-name forms. |
| OCR lifecycle cleanup | `RemindersFragment.setOcrBusy`, callbacks, `recycle` | OCR runs in the background. Buttons are disabled while busy; the busy flag and bitmap are cleaned in both success and failure callbacks, even if the view went away. Failures log a diagnostic and open an error dialog with a manual date-entry fallback. The temp camera file is deleted after loading/cancel. |
| Cross-pet reminder queries and Home deck | `DBHelper.getActiveReminders/getAllReminders`, `HomeFragment.refreshReminder/updateReminderDeck/updateReminderFooter/scheduleDeckAfterLayout`, `HomeReminderAdapter`, `ReminderDeckMath`, `PagerSnapHelper`, `AllRemindersActivity`, `AllReminderAdapter` | `getActiveReminders` returns every incomplete reminder ordered by `due_date`, then id, so Home shows all active reminders nearest first. A horizontal RecyclerView with 12dp end padding and match-parent pages leaves the next card peeking; `PagerSnapHelper` snaps one page at a time. `ReminderDeckMath.peekFraction` turns a card's left offset into 0 (current) to 1 (next), driving 94% scale, 88% alpha and a 6dp drop. `ReminderDeckMath.dotWindowStart` shows at most 6 dots and slides the window around the current page. A one-shot pre-draw listener applies transforms after the pages are laid out; animator scale 0 skips the decorative effects. `getAllReminders` orders active reminders by due date then completed ones, and `AllRemindersActivity` pairs each row with its pet on a worker thread. |
| Swipe-to-delete with confirmation | `util/SwipeToDelete`, `ExpenseAdapter.getItem`, `ReminderAdapter.getItem`, `PetAdapter.getItem`, the three fragments | `ItemTouchHelper.SimpleCallback(0, LEFT)` detects the swipe and draws a red card with the delete icon behind the row. The red card uses the row's bounds and `MaterialCardView.getRadius()` so both cards match. The native full-swipe is disabled (`getSwipeThreshold`/`getSwipeEscapeVelocity` return `Float.MAX_VALUE`), so ItemTouchHelper always snaps the row back; `clearView()` opens the confirmation after that snap-back. This avoids leftover red background or elevation if the user taps Cancel. A 25%-of-row drag arms the delete; data changes only after confirmation. |
| Money, months and budgets | `ExpenseRules`, `MoneyFormat`, `MonthUtils`, `SpendingFragment`, `BudgetDialog`, `ExpenseDialog`, `AppPrefs.getMonthlyBudget/setMonthlyBudget` | Amounts are checked with `BigDecimal` before converting to `double`, avoiding invalid scientific/negative input. `MoneyFormat` always displays `PKR` with US-style grouping so the phone's currency setting cannot change it. Month starts/ends use the local calendar. Progress is clamped to 0-100; over-budget is a separate boolean so text can still show the exact overage. Budget keys include the owner uid and pet id. |
| Background loading and lifecycle state | `MyPetsFragment`, `RemindersFragment`, `SpendingFragment`, `HomeFragment`, `AllRemindersActivity` | DB reads run on a single-thread executor and post results to the main `Handler`. A load token lets old callbacks be ignored after a newer load, `onDestroyView`, or activity destruction. `SpendingFragment` saves `viewedMonth` in `onSaveInstanceState`. `RemindersFragment` removes the one-time quick-action argument after using it so rotation does not open the dialog again. |
| Pure-Java testable rules | `util/ReminderRules`, `VaccineCardParser`, `ExpenseRules`, `MoneyFormat`, `MonthUtils`, `PetAge`, `ReminderDeckMath`, matching tests in `app/src/test` | Keeping dates, parsing, budget and deck math free of Android UI code lets local JUnit tests run quickly without a phone. |

## How the data flows
1. **Add or edit a pet:** My Pets opens `PetEditDialogFragment`. Gallery/camera work copies a photo
   into `files/pet_photos/` as a pending photo. Save validates name/birth date, writes the pet
   with `DBHelper.insertPet/updatePet`, deletes an old replaced photo, and sets a fragment result.
   My Pets or Pet details reloads from SQLite. Cancel cleans up pending work/photo.
2. **Add a reminder by hand:** `ReminderDialog` reads the kind, optional details, date and repeat.
   It builds a title, checks the date is not before today, inserts/updates the row, then calls
   `ReminderScheduler.schedule`. Scheduled work has delay `dueDate - now` (minimum 1 second).
3. **Scan a vaccine card:** `RemindersFragment` starts system camera or gallery picker. `PhotoStore`
   reads EXIF orientation, rotates the bitmap, downscales to at most 2400 px and passes it to ML Kit
   `TextRecognizer`. Extracted text goes to `VaccineCardParser.findDates`, which also accepts
   month-name two-digit years and fixes O/0 and I/l lookalikes in numeric dates.
   `OcrConfirmDialog` asks for confirmation; only the chosen date is passed to `ReminderDialog`,
   which still needs the user's Save tap. If decoding fails, the error dialog offers manual date
   entry instead.
4. **Fire a reminder:** `ReminderWorker` loads the reminder and pet, checks the job is not stale,
   and posts the notification. For a repeating reminder it updates the DB to `nextOccurrence` and
   enqueues future work (`KEEP`). Done/Snooze callbacks update the DB and reschedule or cancel.
   On boot/update/time changes, `BootReceiver` calls `restoreUpcoming`, which adds missing future
   work (`KEEP`).
5. **Track spending:** Spending computes the selected month's start/end, reads that pet's expenses
   on the background executor, then renders total (`ExpenseRules.total`), budget
   (`AppPrefs.getMonthlyBudget`), progress (`ExpenseRules.budgetPercent`) and the expense list.
   Add/edit uses `ExpenseDialog`; set/clear budget uses `BudgetDialog`. Budget changes only touch
   the key for that uid + pet id.
6. **Home preview:** `HomeFragment.onResume` runs a background load of
   `DBHelper.getActiveReminders(uid)` plus the owner's pets, pairs matching pets into
   `ReminderWithPet` entries in due-date order, and submits them to `HomeReminderAdapter`. Each
   card shows a title, pet and due text, avatar and "x of y"; a one-shot pre-draw update applies
   the peek transform after layout. As the user swipes, `updateReminderDeck` recalculates each
   page's scale, alpha and drop from its offset, while `updateReminderFooter` slides the dots (at
   most 6) and hides "Swipe for more" on the last page. Pressing a page or the empty card opens
   `AllRemindersActivity`. Quick actions call `PetPickerDialog.show` and then open
   `PetDetailActivity` with an `ACTION_ADD_REMINDER` or `ACTION_SCAN_CARD` extra.
7. **All reminders and swipe delete:** `AllRemindersActivity` loads `DBHelper.getAllReminders(uid)`
   and the owner's pets on a worker thread, shows loading/empty/error states, and opens a pet when
   a row is tapped. In list fragments, `SwipeToDelete` uses `ItemTouchHelper` to catch a left swipe,
   gets the item from the adapter by position, and calls the existing delete confirmation; only
   confirming deletes, then the list reloads.

## Tests and what they cover
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Result: **`assembleDebug` succeeds; 112 local JUnit tests pass in 18 suites, 0 failures.**
- Stage 5 ended at 83 tests in 13 suites. Stage 6 adds **29 tests in 5 new suites**:
  - `ReminderRulesTest` (6): repeat options/normalization, local day differences, one-time Done,
    repeating next date, 9:00 AM preservation and Snooze.
  - `VaccineCardParserTest` (9): day/month/year and ISO forms, month names both orders, two-digit
    years (numeric and month-name forms), OCR O/0 and I/l lookalike fixes, duplicates/sorting,
    impossible dates, and ignoring phone/batch numbers.
  - `ExpenseRulesTest` (6): positive PKR amount parsing, invalid amounts, totals/budget progress/
    over-budget/remaining, PKR formatting, month navigation and future-date rejection.
  - `PetAgeTest` (3): strict birth-date parse/format, age before/after birthday, future/invalid
    ages.
  - `ReminderDeckMathTest` (5): peek fraction for current/next/halfway pages and clamping, zero
    page width, showing all dots when the total fits, sliding a 6-dot window and no-dot input.
- These are local JUnit tests only. Actual notification posting/timing, Android 13+ permission
  prompt, reboot/time-change restoration, camera/gallery flows, real vaccine-card OCR and EXIF
  rotation, photo cleanup, swipe feel, Home deck peek sizing/dots/hint/snapping/rotation, All
  reminders navigation, accessibility, touch targets, dark mode and visual layout still need a
  physical-device check.

## Three small exercises (simple English)
1. **Leap-day OCR test.** In `VaccineCardParserTest`, add a test that calls
   `VaccineCardParser.findDates("29/02/2024 and 29/02/2026")`. Check that it finds exactly one
   date (29 Feb 2024) and ignores 29 Feb 2026. Read `VaccineCardParser.parse` and explain why
   `Calendar.setLenient(false)` matters. Then explain in two sentences why the parser's result
   still must go through `OcrConfirmDialog`.
2. **Deck peek math.** In `ReminderDeckMathTest`, add assertions that
   `peekFraction(95, 20, 300)` is `0.25f` and `peekFraction(170, 20, 300)` is `0.5f`. Read
   `HomeFragment.updateReminderDeck` and explain why each card uses pivot `(0, 0)` and why the
   next card at `peek = 1` gets scale 0.94, alpha 0.88 and a 6dp drop while the active page uses
   `peek = 0`.
3. **Eight reminders, six dots.** In `ReminderDeckMathTest`, add assertions that
   `dotWindowStart(0, 8, 6)` is `0`, `dotWindowStart(4, 8, 6)` is `1`, and
   `dotWindowStart(7, 8, 6)` is `2`. Read `HomeFragment.renderDots` and explain why the footer
   shows at most 6 dots, how the active dot moves inside that window, and why the card still
   needs the "x of y" counter.
