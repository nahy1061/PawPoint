# Stage 7 learning notes: Guide and rule-based plan

> **Later change (Stage 8 follow-up):** the Guide dashboard now uses one shared pet care guide,
> one shared seven-item checklist (`first_week:General:*`) and one shared cost calculator scope
> (`Other`), with no pet-type tabs. The rule-based plan still asks for a pet type and remembers
> the last built type. The notes below describe the original Stage 7 build; see
> `learning/stage8.md` for the current Guide behavior.

## What this stage does
- **Guide tab (`fragment/GuideFragment`):** the bottom `nav_guide` tab now opens a real dashboard
  instead of the Stage 1 shell. It has a permanent general-guidance disclaimer, five pet-type
  tabs (Dog, Cat, Bird, Rabbit, Other) and cards for the plan, adoption check, first-week
  checklist, cost calculator, pet guide and Pakistan tips. The chosen tab is saved with
  `AppPrefs`, so the Guide reopens on the same pet type.
- **First-week checklist:** every pet type has 8 items (7 shared tasks plus one type-specific
  task). Ticks save straight away in the existing SQLite `checklist` table, so the database stays
  at version 4. Reset asks first and clears only the current pet type's first-week and plan ticks.
- **Cost calculator (`dialog/GuideCostDialogFragment`):** six PKR lines per pet type start with
  clearly labelled **Sample** amounts. Every line can be edited; the total updates as you type.
  Inputs must be 0 to 99,999,999.99 with at most two decimals. Invalid fields show errors and
  block Save. **Reset to Sample** fills the fields again, but nothing is saved until **Save**.
  Saved amounts live in `AppPrefs`, and unsaved edits survive rotation.
- **Guide content (`util/GuideContent`):** three short paragraphs for each pet type and four
  Pakistan tips (summer heat, power cuts, monsoon, emergency readiness). Health-related lines say
  **Needs vet review**. The screen says this is general guidance, not a replacement for a vet.
- **Adoption readiness check (`AdoptionQuizActivity`):** four questions about budget, space, time
  and family support. Supportive answers score 2, middle answers score 1 and "Not yet" scores 0.
  The total gives one of three supportive results (prepare first, almost ready, look ready). It
  is not a pass/fail test. All four questions must be answered, and answers plus the result card
  survive rotation. Nothing is sent to a server.
- **Rule-based plan (`GuidePlanActivity`):** the user enters pet type, age in whole months
  (0-600), first-month budget and city, then taps **Build my plan**. The result shows a summary,
  a rough age group, a first-month estimate built from the saved calculator amounts, remaining or
  extra budget, a checklist (first-week items plus an age prompt and budget review) and up to five
  nearby saved places. Editing the inputs does not change the result until Build is tapped again.
  The form inputs and the built plan both survive rotation.
- **Nearby places:** the plan shows saved OpenStreetMap and user places within the saved Explore
  radius (5-30 km) of the chosen city centre, nearest first. Tapping a row opens the existing
  place details dialog. Saved rows work offline. **Refresh places** uses the same free Overpass
  service and 24-hour cache rule as Explore. No new library or permission was added.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| Pet-type state in `SharedPreferences` | `AppPrefs.getGuidePetType/setGuidePetType`, `GuideFragment.setupPetTabs/renderPetType` | A `TabLayout` only holds the selected tab while the view exists. Saving the type means the Guide, the plan screen and rotation all agree on the same pet type without passing values through every screen. |
| Scoped checklist keys and table reuse | `GuidePlanRules.firstWeekKeys/planChecklistKeys`, `DBHelper.getDoneChecklistKeys/setChecklistDone/clearChecklistForType` | The `checklist` table already existed from Stage 2. Keys such as `first_week:Dog:space` and `plan:Dog:age_young` include the pet type, so two pet types never share a tick. `clearChecklistForType` deletes only rows whose key starts with that type. `item_key` is the primary key, so `CONFLICT_REPLACE` saves each tick safely. |
| Dialog callback through the child FragmentManager | `GuideFragment.openCostDialog`, `GuideCostDialogFragment.Listener/getParentFragment` | A dialog shown on `getChildFragmentManager()` has GuideFragment as its parent, so `getParentFragment()` returns the fragment that implements `Listener`. Showing it on the parent manager would return `null` and the Guide total would not refresh after Save. The same manager must be used for `findFragmentByTag`. |
| Dialog state and rotation | `GuideCostDialogFragment.onCreateDialog/onSaveInstanceState` | Android recreates a dialog after rotation. The fields would otherwise reload the old saved values and lose unsaved typing. Saving the six raw strings and restoring them in `onCreateDialog` keeps unsaved edits. Reset only fills fields; `save()` is the only place that writes to `AppPrefs`. |
| Pure-Java rules for easy tests | `util/GuidePlanRules`, `util/AdoptionQuizRules`, matching files in `app/src/test` | Rules about ages, money, scores, checklist keys and nearby sorting do not need Android classes. They can be tested on the computer in milliseconds, and the activities stay thin and easy to read. |
| Careful money parsing | `GuidePlanRules.parseAmount`, `GuideCostDialogFragment.updateTotal/save` | `BigDecimal` with a digit regex rejects scientific notation (`1e3`), extra decimals and signs, then checks the maximum before converting to `double`. The dialog sums only valid lines live, while Save re-checks every line and shows an error on each bad one. |
| Supportive quiz scoring | `AdoptionQuizRules.OPTION_SCORES/score/resultForScore`, `AdoptionQuizActivity.collectAnswers/showResult` | Radio button ids are mapped to answer numbers 0, 1 or 2, then to scores 2, 1 or 0. `score()` returns -1 for missing or bad answers so submit can show one clear error. `resultForScore` turns totals into supportive bands, never a pass/fail verdict. |
| Explicit rotation state in activities | `AdoptionQuizActivity.onSaveInstanceState`, `GuidePlanActivity` `STATE_*` keys and `onSaveInstanceState/restoreBuiltPlan` | Views can be recreated with empty values after rotation. Saving the quiz answers/result flag and the plan's form values plus separate built values keeps the screen exactly as the user left it. Built values are stored separately so editing the form does not silently change the shown plan. |
| Offline-first nearby places | `GuidePlanRules.nearbyPlaces`, `PlaceArea.filterForCityBrowse`, `DBHelper.getExplorePlaces`, `GuidePlanActivity.renderPlacesFromCache` | The plan first filters already-cached rows around the chosen city centre. Pinned places come first by distance, then unpinned user places that belong to the city, with name and id as ties. This works with no internet and reuses the same filtering rules as Explore. |
| Shared Overpass cache and stale callbacks | `GuidePlanActivity.currentCacheKey/maybeRefreshPlaces`, `SyncPolicy.exploreCacheKey/shouldRefreshOsm`, `OverpassRepository.fetchAndCache`, `AppPrefs.getOsmSyncKey/setOsmSync` | The cache key contains city and radius, so a fetch is reused for 24 hours unless the user taps Refresh. While fetching, the button is disabled. If the activity rotates, finishes or the built city changes before the reply arrives, `isFinishing`/`isDestroyed` and a cache-key check stop the old reply from updating the wrong screen. |

## How the data flows
1. **Open Guide:** `MainActivity` shows `GuideFragment` for `nav_guide`. The fragment reads the
   saved pet type from `AppPrefs`, selects that tab without firing a change, loads done checklist
   keys from SQLite and shows the saved calculator total. Selecting a tab saves the new type and
   redraws the checklist, total, guide paragraphs and the type sent to `GuidePlanActivity`.
2. **Tick or reset a checklist:** tapping a `MaterialCheckBox` calls
   `DBHelper.setChecklistDone(key, checked)` immediately. The progress line counts the boxes on
   screen. Reset asks in a dialog; confirming calls `clearChecklistForType(type)` and redraws.
   The Plan screen reads the same table, so first-week ticks are shared between both screens.
3. **Edit costs:** Guide opens `GuideCostDialogFragment` for the selected type. The dialog fills
   six fields from `AppPrefs.getGuideCosts` (sample defaults for lines never edited). A
   `TextWatcher` recalculates the total as the user types. Save validates all six, stores them per
   pet type, calls `GuideFragment.onGuideCostsChanged` and closes. The plan's estimate reads those
   same saved amounts when it renders.
4. **Take the quiz:** `AdoptionQuizActivity` reads the four checked radio buttons into an `int[]`
   of option indexes. `AdoptionQuizRules.score` turns them into a total. Missing answers show an
   error and hide any old result. A complete answer shows one of three result cards; retake clears
   every group and hides the result. Rotation saves both the answers and whether a result was
   showing.
5. **Build a plan:** `GuidePlanActivity.buildPlan` validates the age and budget first. If they
   are valid it copies the form into separate built values, renders the summary, estimate
   breakdown, budget text and checklist, shows cached nearby places and maybe starts a refresh.
   Invalid inputs show errors under the fields and leave any previously built plan unchanged.
6. **Load nearby places:** `renderPlacesFromCache` calls `DBHelper.getExplorePlaces`, filters and
   sorts with `GuidePlanRules.nearbyPlaces`, and creates up to five clickable rows. If online,
   `maybeRefreshPlaces` checks `SyncPolicy.shouldRefreshOsm` with
   `SyncPolicy.exploreCacheKey(builtCity, detectedCity, false, 0, 0, radius)`. A forced or stale
   fetch calls `OverpassRepository.fetchAndCache` at the city centre; on success it saves the
   cache key/time and redraws. On an error or with no network it shows a status message but leaves
   the saved rows in place.

## Tests and what they cover
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Result: **`assembleDebug` succeeds; 130 local JUnit tests pass in 20 suites, 0 failures.**
- Stage 6 ended at 112 tests in 18 suites. Stage 7 adds **18 tests in 2 new suites**:
  - `GuidePlanRulesTest` (12): pet-type normalization and stored names, unique per-type
    first-week keys, plan keys with age and budget prompts, invalid ages skipping the age prompt,
    age-band boundaries from 0 to 600 months, sample costs being valid and fresh per call,
    amount parsing (zero, decimals, max, blanks, negatives, scientific notation, extra decimals,
    text and over-limit), totals and invalid arrays, budget comparisons and over-limit budgets,
    plain-number formatting, and nearby place city scoping, distance/name/id ordering and limits.
  - `AdoptionQuizRulesTest` (6): all-best, all-middle and all-lowest totals, the 0-8 score
    boundaries and result bands, missing or invalid answers, question/option ranges and option
    score lookup.
- These are local JUnit tests only. The Guide tab layout, pet-tab persistence, checklist Reset
  dialog, calculator keyboard/errors/rotation and Guide total refresh after Save, quiz
  radio-button layout and rotation, plan form validation and scroll, plan rotation, checklist
  sharing between Guide and Plan, cached places, live Refresh and offline/online states, dark
  mode, small screens, keyboard overlap and accessibility still need a physical-device check.

## Three small exercises (simple English)
1. **More money tests.** In `GuidePlanRulesTest.amountParsingAcceptsZeroAndRejectsBadInput`,
   add checks that `GuidePlanRules.parseAmount("1,500.25")` is `1500.25` and that
   `parseAmount("10.")` and `parseAmount(".5")` return `-1`. Read `GuidePlanRules.parseAmount`
   and explain in two sentences why the regex and `BigDecimal` are safer than
   `Double.parseDouble` alone.
2. **Mixed quiz answers.** In `AdoptionQuizRulesTest`, add assertions that
   `AdoptionQuizRules.score(new int[]{0, 1, 1, 1})` is `5` and `resultForScore(5)` is
   `RESULT_ALMOST_READY`, and that `score(new int[]{0, 0, 0, 1})` is `7` and `resultForScore(7)`
   is `RESULT_READY`. Read `AdoptionQuizRules.score` and `AdoptionQuizActivity.showResult`, then
   explain why the app shows supportive guidance instead of a pass/fail label.
3. **Older dogs still get a plan.** In `GuidePlanRulesTest`, add a test that calls
   `GuidePlanRules.planChecklistKeys(Pet.TYPE_DOG, 600)` and checks that it has 10 items,
   including `plan:Dog:age_older` and `plan:Dog:budget_check`. Then read
   `GuidePlanActivity.renderChecklist` and `DBHelper.clearChecklistForType` and explain why the
   pet type is part of every key and why Reset removes both `first_week:Dog:%` and `plan:Dog:%`
   rows.
