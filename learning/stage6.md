# Stage 6 learning notes: My Pets, reminders, notifications, OCR and spending

## What this stage does
- **My Pets** is now a real bottom tab (`MyPetsFragment`) instead of a placeholder. Owners add,
  edit, open and delete local pet profiles. A profile stores name, optional breed/birth date,
  type and optional photo.
- **Pet photos** are copied into app-private storage. Gallery picking needs no storage permission;
  the system camera writes a temporary cache file shared through a `FileProvider`, so no camera
  permission is needed either. Without a photo, pet cards show the bundled dog/cat image or the
  pet's initial.
- **Pet details** (`PetDetailActivity`) has Reminders and Spending tabs and a delete action.
  Deleting a pet removes its reminders, expenses, pending reminder work, notifications and its
  owned photo. The pet/reminder/expense rows are always filtered by the signed-in `uid`.
- **Home** shows the owner's real next unfinished reminder, or a friendly empty hint. Add reminder
  and Scan card quick actions first open a pet picker, then go to that pet's Reminders tab. If
  there are no pets, they send the user to My Pets. The Stage 1 sample reminder and its strings
  are gone; the tip is still marked Sample / Needs vet review.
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
  photo or chooses an image, the app reads text, and `VaccineCardParser` suggests dates. A
  confirmation dialog always asks the user to choose/check a date first, labelled
  "Needs vet review". Only after that does `ReminderDialog` open and let the user save. OCR never
  auto-saves and never gives medical advice.
- **Spending** shows one pet's month in PKR. Previous/next arrows move between months, but next
  stops at the current month. A summary card shows total spent and the per-pet monthly budget
  stored in `AppPrefs`; progress stops at 100% and over-budget text turns to the error colour.
  Users add, edit and delete expenses, and expense dates cannot be in the future.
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
| Offline OCR with a human checkpoint | `RemindersFragment.recognizeFromUri/startOcr/handleScanText`, `PhotoStore.loadFromUri`, `VaccineCardParser.findDates`, `OcrConfirmDialog`, `ReminderDialog` | ML Kit reads text locally. The parser only finds date patterns (ISO, day/month/year, month names) and checks real calendar dates; it does not decide the vaccine schedule. `OcrConfirmDialog` shows suggested dates plus "Choose another date" and "Needs vet review". The reminder is not saved until the user continues and taps Save in `ReminderDialog`. |
| OCR lifecycle cleanup | `RemindersFragment.setOcrBusy`, callbacks, `recycle` | OCR runs in the background. Buttons are disabled while busy; the busy flag and bitmap are cleaned in both success and failure callbacks, even if the view went away. The temp camera file is deleted after loading/cancel. |
| Money, months and budgets | `ExpenseRules`, `MoneyFormat`, `MonthUtils`, `SpendingFragment`, `BudgetDialog`, `ExpenseDialog`, `AppPrefs.getMonthlyBudget/setMonthlyBudget` | Amounts are checked with `BigDecimal` before converting to `double`, avoiding invalid scientific/negative input. `MoneyFormat` always displays `PKR` with US-style grouping so the phone's currency setting cannot change it. Month starts/ends use the local calendar. Progress is clamped to 0-100; over-budget is a separate boolean so text can still show the exact overage. Budget keys include the owner uid and pet id. |
| Background loading and lifecycle state | `MyPetsFragment`, `RemindersFragment`, `SpendingFragment` | DB reads run on a single-thread executor and post results to the main `Handler`. A `loadToken` lets old callbacks be ignored after a newer load or `onDestroyView`. `SpendingFragment` saves `viewedMonth` in `onSaveInstanceState`. `RemindersFragment` removes the one-time quick-action argument after using it so rotation does not open the dialog again. |
| Pure-Java testable rules | `util/ReminderRules`, `VaccineCardParser`, `ExpenseRules`, `MoneyFormat`, `MonthUtils`, `PetAge`, matching tests in `app/src/test` | Keeping dates, parsing and budget math free of Android UI code lets local JUnit tests run quickly without a phone. |

## How the data flows
1. **Add or edit a pet:** My Pets opens `PetEditDialogFragment`. Gallery/camera work copies a photo
   into `files/pet_photos/` as a pending photo. Save validates name/birth date, writes the pet
   with `DBHelper.insertPet/updatePet`, deletes an old replaced photo, and sets a fragment result.
   My Pets or Pet details reloads from SQLite. Cancel cleans up pending work/photo.
2. **Add a reminder by hand:** `ReminderDialog` reads the kind, optional details, date and repeat.
   It builds a title, checks the date is not before today, inserts/updates the row, then calls
   `ReminderScheduler.schedule`. Scheduled work has delay `dueDate - now` (minimum 1 second).
3. **Scan a vaccine card:** `RemindersFragment` starts system camera or gallery picker. The image is
   loaded/downscaled and passed to ML Kit `TextRecognizer`. Extracted text goes to
   `VaccineCardParser.findDates`. `OcrConfirmDialog` asks for confirmation; only the chosen date is
   passed to `ReminderDialog`, which still needs the user's Save tap.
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
6. **Home preview:** `HomeFragment.onResume` calls `DBHelper.getNextReminder(uid)`, loads the pet,
   and binds the title, due text and avatar. If nothing is pending it shows the "no reminders"
   hint. Quick actions call `PetPickerDialog.show` and then open `PetDetailActivity` with an
   `ACTION_ADD_REMINDER` or `ACTION_SCAN_CARD` extra.

## Tests and what they cover
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Result: **`assembleDebug` succeeds; 105 local JUnit tests pass in 17 suites, 0 failures.**
- Stage 5 ended at 83 tests in 13 suites. Stage 6 adds **22 tests in 4 new suites**:
  - `ReminderRulesTest` (6): repeat options/normalization, local day differences, one-time Done,
    repeating next date, 9:00 AM preservation and Snooze.
  - `VaccineCardParserTest` (7): day/month/year and ISO forms, month names both orders, two-digit
    years, duplicates/sorting, impossible dates, and ignoring phone/batch numbers.
  - `ExpenseRulesTest` (6): positive PKR amount parsing, invalid amounts, totals/budget progress/
    over-budget/remaining, PKR formatting, month navigation and future-date rejection.
  - `PetAgeTest` (3): strict birth-date parse/format, age before/after birthday, future/invalid
    ages.
- These are local JUnit tests only. Actual notification posting/timing, Android 13+ permission
  prompt, reboot/time-change restoration, camera/gallery flows, real vaccine-card OCR, photo
  cleanup, rotation, accessibility, touch targets, dark mode and visual layout still need a
  physical-device check.

## Three small exercises (simple English)
1. **Leap-day OCR test.** In `VaccineCardParserTest`, add a test that calls
   `VaccineCardParser.findDates("29/02/2024 and 29/02/2026")`. Check that it finds exactly one
   date (29 Feb 2024) and ignores 29 Feb 2026. Read `VaccineCardParser.parse` and explain why
   `Calendar.setLenient(false)` matters. Then explain in two sentences why the parser's result
   still must go through `OcrConfirmDialog`.
2. **Snooze from a future date.** In `ReminderRulesTest`, add a test where `snoozeOneDay` gets a
   due date tomorrow at 9:00 AM and `now` today at noon. Check that the result is the day after
   tomorrow at 9:00 AM. Read `ReminderRules.snoozeOneDay` and explain why `Math.max(now, dueDate)`
   is used instead of always using `now`.
3. **Over-budget UI values.** In `ExpenseRulesTest`, add assertions that
   `budgetPercent(1200, 1000)` is `100`, `remaining(1200, 1000)` is `0`, and
   `isOverBudget(1200, 1000)` is `true`. Read `SpendingFragment.renderSummary` and explain why
   the progress bar uses `budgetPercent` but the text uses `isOverBudget` and `MoneyFormat`.
