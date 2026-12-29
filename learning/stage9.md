# Stage 9 learning notes: motion, dark-mode audit and release APK

## What this stage does
- **Heart pop (`res/anim/heart_pop.xml`, `util/MotionUtils.popHeart`):** when you tap like,
  the heart icon quickly grows to 1.3x and settles back. The pop runs **on the tap itself**
  (`CommunityFragment.onToggleLike` calls `adapter.popLike`, `PostDetailActivity.toggleLike`
  calls `MotionUtils.popHeart(ivLike)` right after rendering) - it never waits for
  Firestore, so it appears immediately instead of seconds later on a slow connection.
  Liked hearts use their own red, `@color/pp_heart` (`#DC2626`, night `#FF8A80`), lighter
  than the rose tag ink. The feed rebinds the row with a payload
  (`PostAdapter.PAYLOAD_REBIND`) so RecyclerView skips its cross-fade change animation,
  which used to draw the old empty heart on top of the popping one (the "cut" on the right).
- **Motion setting (`MotionUtils.animationsEnabled`):** every pop first checks the phone's
  animator duration scale (`Settings.Global.ANIMATOR_DURATION_SCALE`). When the user turns
  system animations off, the scale is 0 and the pop is skipped - the DESIGN.md rule
  "Turn off when system animations are disabled".
- **Instant like sync (`CommunityRepository.setLike`, `util/LikeSyncRules`):** the screen
  always shows what the user wants (`likedIds` / `likedByMe`). One background request per
  post makes the server match that state. Taps are never blocked by a busy flag: undo
  happens on the next tap, and a request that finishes late starts one follow-up request
  if the screen has moved on (`LikeSyncRules.needsResync`). On an error the UI rolls back
  to the last server-confirmed state and shows the toast.
- **Cache-first loads (`loadVisiblePosts`, `loadPost`, `loadComments`):** every read runs
  in two phases - `Source.CACHE` first (local, milliseconds, already contains this
  phone's own writes), then `Source.SERVER` when online for the fresh truth. Publishing,
  editing or deleting a post shows right when you return to the screen, because the cache
  copy is painted before the server round-trip finishes. If the server phase fails after
  a cache paint, the stale screen stays up with the offline banner instead of an error page.
- **Button squish (`res/animator/button_squish.xml`):** a state-list animator scales a
  button to 0.94 while pressed (120 ms) and back to 1 on release (160 ms). It is attached
  in `values/themes.xml` to `PawPoint.Button`, `PawPoint.Button.Material` and
  `PawPoint.Button.Outlined`, so primary, soft, peach, outlined and Material buttons all
  squish without touching each layout. Phone testing found the first version (0.96 for
  90 ms) too subtle, so the values were strengthened.
- **Dark-mode audit:** checked every layout, drawable and Java file for hardcoded colours.
  All semantic colours use `@color/...` with a night value in `values-night/colors.xml`.
  The hex codes that remain are on purpose: the always-dark splash, Google's logo colours,
  white glyph icons and the launcher background. Nothing needed fixing; the audit is the work.
- **Release APK (`app/build.gradle.kts`, `app/proguard-rules.pro`):** `assembleRelease` now
  builds a signed, R8-minified APK. The keystore (`keystore/pawpoint-release.jks`) and its
  passwords (in `local.properties`) are gitignored, so no secret is ever committed.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| XML view animation | `res/anim/heart_pop.xml`, `MotionUtils.popHeart` | The two `<scale>` steps (grow, then shrink with a `startOffset`) describe the motion as data, not code. `AnimationUtils.loadAnimation` plays it on the icon view. |
| Respecting the system motion setting | `MotionUtils.animationsEnabled(float)` and `Settings.Global.ANIMATOR_DURATION_SCALE` | Some users disable animations for comfort or battery. The scale is 0 when they do; checking it before starting keeps the app respectful. The float rule is a separate pure method so a JUnit test can cover it without a phone. |
| State-list animator | `res/animator/button_squish.xml`, `android:stateListAnimator` in `themes.xml` | A `<selector>` picks the animator for `state_pressed` and the default case. One file gives every button the same press feedback, instead of Java touch listeners in dozens of screens. |
| Animators follow the motion setting for free | `button_squish.xml` ObjectAnimators | ObjectAnimator reads the same animator duration scale. At 0 it jumps to the end value instantly, so the button still works but does not visibly squish. No extra check is needed. |
| One-time animation on rebind | `PostAdapter.popLike`, `popLikeIds` set in `onBindViewHolder` | RecyclerView reuses views, so starting an animation directly is fragile. The adapter remembers which id should pop, rebinds that row, plays the pop while binding and forgets the id - it can only fire once. |
| Payload rebind skips the change animation | `notifyItemChanged(i, PAYLOAD_REBIND)` in `PostAdapter.popLike`/`notifyPostChanged` | `notifyItemChanged(i)` alone makes RecyclerView cross-fade the old row over the new one for 250 ms. The old empty heart sat on top of the popping filled heart and looked like a cut. Passing a payload tells RecyclerView to just rebind the row. |
| Optimistic UI + desired-state sync | `CommunityFragment.onToggleLike`/`syncLike`, `PostDetailActivity.toggleLike`/`syncLike` | The UI flips on the tap (desired state) and never blocks re-taps. A single-flight sync per post pushes that state to Firestore; `LikeSyncRules.needsResync` decides whether a follow-up request is needed. The user feels no network delay at all. |
| Idempotent transaction (set, don't flip) | `CommunityRepository.setLike`, `LikeSyncRules.nextAction` | A blind "toggle" breaks when taps queue up, so the transaction sets the state the screen wants. If the server already matches it returns NOOP and writes nothing - important because the security rules only allow a likeCount change of exactly +1/-1, which a same-value update would fail. |
| Cache-first two-phase read | `CommunityRepository.loadVisiblePosts`/`loadPost`/`loadComments` (`Source.CACHE` then `Source.SERVER`) | Firestore keeps a local copy of everything this phone has read or written. Reading it first paints the screen in milliseconds; the server read then refreshes it. A failed server read after a cache paint keeps the stale screen instead of showing an error. |
| A local tap beats a stale read | `tappedSinceLoad`/`syncingIds` (feed), `likeEdits`/`likeSyncing` (detail) | A refresh can start before a like write lands. If a read that began earlier tried to overwrite the heart, the like would flicker or undo itself. Posts with local like activity are skipped when adopting a refresh; only the last server-confirmed count is re-applied. |
| Auditing instead of rewriting | `values/colors.xml` vs `values-night/colors.xml`, layout/drawable/Java hex scan | Dark mode works when every colour is a resource with a night twin. Finding that the audit already passes is a valid Stage 9 result; only intentional brand colours stay hardcoded. |
| R8/ProGuard keep rules | `proguard-rules.pro` (`model/**`, `data/remote/**`) | R8 renames and deletes code it thinks is unused. Gson builds Overpass DTOs by reflection, so their field names must survive; the keep rules stop R8 from breaking JSON parsing in the release build. |
| Secrets stay out of git | `keystore/*.jks` and `local.properties` in `.gitignore`, signing config read at build time | A committed keystore or password can never be revoked cleanly. The Gradle file only names the properties; the actual values live in an ignored file on this computer. |
| Signed vs unsigned release | `signingConfigs.create("release")`, `validateSigningRelease`, `apksigner verify --print-certs` | Android only installs an APK whose signature matches. The build signs automatically when `local.properties` has the keys, and `apksigner` proves it afterwards. |

## How it works
1. **User likes a post:** `onToggleLike` flips `likedIds` (or `likedByMe`), bumps the count,
   pops the heart immediately and marks the post in `tappedSinceLoad`. It then calls
   `syncLike` unless a request is already in flight for that post - so a second tap to undo
   is drawn at once and only queued as the new target.
2. **The sync:** `CommunityRepository.setLike` runs the Firestore transaction. Inside,
   `LikeSyncRules.nextAction` reads post + like doc and returns CREATE, DELETE, NOOP or
   REJECT; `nextCount` computes the new counter (never below 0). NOOP performs zero
   writes, so the rules' `likeIncrement` check is never sent a same-value update.
3. **When the answer arrives:** `serverLiked`/`serverCount` remember the confirmed truth.
   If the screen still agrees (`needsResync` false), the count is adopted. If the user
   tapped again meanwhile, `syncLike` runs once more with the state the screen now shows.
   On an error the UI is rolled back to the confirmed truth and a toast explains why.
4. **Opening the feed or a post:** the repository reads `Source.CACHE` first and fires the
   normal callback with that data (posts + like docs from the local copy), so the screen
   paints immediately. It then reads `Source.SERVER` and fires the callback again with the
   fresh data. When adopting a refresh, posts marked by `tappedSinceLoad`/`syncingIds`
   (or `likeEdits`/`likeSyncing` on the detail screen) keep their local like state, because
   a read that started before the write cannot be allowed to undo it.
5. **Pop or not:** `popHeart` first calls `animationsEnabled(view.getContext())`, which reads
   `Settings.Global.ANIMATOR_DURATION_SCALE`. 0 or negative means "no motion" and the method
   returns without touching the view; otherwise it clears any old animation and starts
   `R.anim.heart_pop`.
6. **Button press:** pressing any button styled `PawPoint.Button*` makes the theme's
   `stateListAnimator` run the pressed animator (scale 0.94 over 120 ms); releasing runs the
   default animator (back to 1 over 160 ms). With system animations off both finish instantly.
7. **Release build:** `assembleRelease` loads `local.properties`, fills the `release`
   signing config, runs R8 with `proguard-android-optimize.txt` + `proguard-rules.pro`, then
   packages and signs `app-release.apk`. `lintVitalRelease` runs as part of the build.

## Tests
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Result: **159 local JUnit tests pass in 24 suites, 0 failures.** Stage 9 adds
  `MotionUtilsTest` (2 tests: scale 1 / 0.5 / 10 enable motion, scale 0 and -1 disable it)
  and `LikeSyncRulesTest` (8 tests: the CREATE/DELETE/NOOP/REJECT table, count arithmetic
  including the floor at 0, and `needsResync` for all four combinations).
- `lintDebug` passes with the same pre-existing warnings as before.
- Local tests cannot check how an animation feels, how fast the network is, or whether a
  cache read paints before the server answers. Those need a phone.

## Still needs a phone check
- **Speed feel:** tap like - the heart flips and pops at once; tap again immediately to
  undo - it undoes at once (no waiting for the previous request). Return from creating or
  editing a post - it appears/updates in the feed and detail without a long pause.
- Heart pop on the feed and detail with system animations on; nothing visible when they are
  off (Settings → Accessibility → Remove animations).
- Button squish on primary, outlined and Material buttons - it should now be clearly
  visible (0.94); card action buttons stay still.
- Settings → Theme: light, dark and system on Home, Explore, Guide, Community, My Pets and
  every sub-screen; no unreadable text or white flashes.
- Install `app\build\outputs\apk\release\app-release.apk` on a phone: it opens, signs in
  (email + Google), reminders/OCR/prices/community/maps all work - this is the R8 runtime
  check that local tests cannot do. Note the APK is about 48.8 MB because ML Kit's text
  model is bundled.

## Try it yourself
1. In `LikeSyncRules.nextAction`, change the NOOP case so it returns CREATE instead, run
   the unit tests, and read which test fails. Why would double-writing break the security
   rules even though the heart on screen looks right?
2. Open `CommunityRepository.loadVisiblePosts` and delete the first `query.get(Source.CACHE)`
   block (keep only the server read). Rebuild, open Community with the phone in airplane mode
   after loading it once. What does the user now see, and which phase was preventing that?
3. In `CommunityFragment.onToggleLike`, put the `if (syncingIds.contains(postId)) return;`
   check back at the top (before the heart flips). Tap like and immediately tap again on a
   slow network. What does the screen show, and why is the check worse there than where it
   is now?
