# Stage 2 learning notes: Firebase Auth, SQLite v2, SharedPreferences, sync and rules

## What this stage did
- Replaced the fake local accounts with **Firebase Authentication** (email + password). Register,
  Login and Forgot password now call Firebase; password reset is a real emailed link.
- Added **SharedPreferences** (`data/local/AppPrefs.java`) for small settings: city, saved place
  filter/sort, onboarding flag and theme (System / Light / Dark). `PawPointApp` applies the theme
  before any screen is created, and Settings uses it.
- Upgraded **SQLite to version 2** (`data/DBHelper.java`): places gained `cloud_id`, `updated_at`,
  `owner_uid` and `source`. New tables: `favourites`, `pets`, `reminders`, `expenses`, `checklist`.
  Old version-1 databases are migrated in `onUpgrade` (no crash for existing installs).
- Added **sync** (`data/repo/SyncRepository.java`, `util/SyncPolicy.java`): signed-in users get a
  `users/{uid}` profile, and their own user-added places are uploaded/pulled from Firestore using
  **last write wins** on `updatedAt`. Sample rows stay local and are never uploaded.
- Added **security rules** (`firestore.rules`): deny by default, owners only for private data,
  creator-owned public rows, one like and one report per user, counters change by ±1 together with
  the matching document, and a post hides at 3 reports. `vetVerified` can only be set in the console.
- Removed `ResetPasswordActivity` (real email links replaced it) and the old demo account.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| Firebase Auth session | `AuthRepository`, `LoginActivity`, `SessionManager` | Firebase proves who the user is; we cache uid/name/email so the app can greet the user and label their rows without waiting for the network. |
| Auth error codes | `util/AuthErrorMapper.java`, `res/values/strings.xml` | Firebase sends codes like `ERROR_WRONG_PASSWORD`. Mapping code → string id keeps the logic testable and the UI short. |
| Email reset link | `ForgotPasswordActivity` → `AuthRepository.sendPasswordReset` | Firebase emails the link, so the app never handles new passwords or needs a reset screen. |
| SharedPreferences | `data/local/AppPrefs.java`, `SessionManager.java` | Tiny key-value settings are faster and simpler than a SQLite table. Not for lists of data. |
| Application class | `PawPointApp.java`, `AndroidManifest.xml` (`android:name=".PawPointApp"`) | Runs once before every Activity, so the saved theme can be applied before the first screen draws. |
| SQLiteOpenHelper versioning | `DBHelper.DB_VERSION = 2`, `onUpgrade` | Android only calls `onCreate` for new installs. Existing phones run `onUpgrade`, so old tables are altered instead of lost. |
| Cloud id + updatedAt | `Place.cloudId`, `Place.updatedAt`, `DBHelper` columns | A local row needs a stable id in Firestore (`cloudId`) and a timestamp so two phones can decide who is newer. |
| Last write wins | `SyncPolicy.remoteShouldOverwrite`, `localShouldPush`, `SyncRepository` | Simple merge rule: newer timestamp wins; equal timestamps do nothing. Pure Java so it can be unit tested. |
| Firestore rules | `firestore.rules` | The server must enforce who can read/write, because anyone can call the API with the app's config. Rules are the real security, not the UI. |
| `exists` / `getAfter` in rules | `firestore.rules` likes/reports/comments | `getAfter` looks at the document *after* the whole batch/transaction, so likes and the post's `likeCount` must change together. |
| Unit tests for pure logic | `SyncPolicyTest.java` | Rules like "newer remote wins" and "sample rows never sync" need no Android or network to test. |

## How sync works (short version)
1. `MainActivity` (or saving/deleting a place) calls `SyncRepository.syncIfSignedIn`.
2. The repo writes the user's `name`/`email`/`updatedAt` to `users/{uid}` (merge, so it creates or updates).
3. It asks Firestore for `places` where `ownerUid == my uid`.
4. For each remote place: if there is no local row, insert it; if the remote `updatedAt` is newer,
   overwrite the local row (`SyncPolicy.remoteShouldOverwrite`).
5. For each local user place: if it has never been uploaded (no `cloudId`) or its `updatedAt` is
   newer than the remote copy, upload it (`SyncPolicy.localShouldPush`). A new row gets its
   `cloudId` from the new Firestore document id and saves it locally.
6. Sample rows (`source = sample`, no owner) are skipped by `SyncPolicy.canSyncPlace`.
7. Deleting a user place deletes the local row and calls `deleteRemotePlace` for the cloud copy.

## Small exercises (try them yourself)
1. Open `data/local/AppPrefs.java`. Change `DEFAULT_CITY` to your city, install on the phone, and
   look at the city on the Home header before you touch Settings. Then set a city in Settings,
   close the app from recents, reopen it, and explain where the kept value is stored.
2. In `SyncPolicy.java`, change `remoteShouldOverwrite` to use `>=` instead of `>`. Run
   `.\gradlew.bat testDebugUnitTest` and read which test fails. Why is "strictly newer" safer when
   two phones have the same timestamp?
3. Register two accounts (A and B) on the app. Add a place while logged in as A, then log in as B
   and check Firestore in the console: whose `ownerUid` is on the place? Try editing the rules to
   allow anyone to update `places`, publish them, and test whether B can edit A's place. Explain in
   one sentence why the app's hidden edit button is not enough security. (Change the rules back!)
