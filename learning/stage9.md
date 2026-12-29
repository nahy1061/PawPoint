# Stage 9 learning notes: motion, dark-mode audit and release APK

## What this stage does
- **Heart pop (`res/anim/heart_pop.xml`, `util/MotionUtils.popHeart`):** when a like is
  really saved, the heart icon quickly grows to 1.3x and settles back. The feed pops the card
  heart (`PostAdapter.popLike`, triggered from `CommunityFragment.onToggleLike`'s success
  callback) and the detail screen pops its big heart (`PostDetailActivity.toggleLike`). The
  pop only runs after Firestore confirms the like, so a failed like never celebrates.
- **Motion setting (`MotionUtils.animationsEnabled`):** every pop first checks the phone's
  animator duration scale (`Settings.Global.ANIMATOR_DURATION_SCALE`). When the user turns
  system animations off, the scale is 0 and the pop is skipped - the DESIGN.md rule
  "Turn off when system animations are disabled".
- **Button squish (`res/animator/button_squish.xml`):** a state-list animator scales a button
  to 0.96 while pressed and back to 1 on release. It is attached in `values/themes.xml` to
  `PawPoint.Button`, `PawPoint.Button.Material` and `PawPoint.Button.Outlined`, so primary,
  soft, peach, outlined and Material buttons all squish without touching each layout.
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
| Auditing instead of rewriting | `values/colors.xml` vs `values-night/colors.xml`, layout/drawable/Java hex scan | Dark mode works when every colour is a resource with a night twin. Finding that the audit already passes is a valid Stage 9 result; only intentional brand colours stay hardcoded. |
| R8/ProGuard keep rules | `proguard-rules.pro` (`model/**`, `data/remote/**`) | R8 renames and deletes code it thinks is unused. Gson builds Overpass DTOs by reflection, so their field names must survive; the keep rules stop R8 from breaking JSON parsing in the release build. |
| Secrets stay out of git | `keystore/*.jks` and `local.properties` in `.gitignore`, signing config read at build time | A committed keystore or password can never be revoked cleanly. The Gradle file only names the properties; the actual values live in an ignored file on this computer. |
| Signed vs unsigned release | `signingConfigs.create("release")`, `validateSigningRelease`, `apksigner verify --print-certs` | Android only installs an APK whose signature matches. The build signs automatically when `local.properties` has the keys, and `apksigner` proves it afterwards. |

## How it works
1. **User likes a post:** the Stage 8 optimistic heart changes first. When the Firestore
   transaction succeeds, `CommunityFragment` calls `adapter.popLike(postId)`, which marks the
   id and rebinds that row; `onBindViewHolder` sees the marked id, calls
   `MotionUtils.popHeart(h.likeIcon)` and clears the mark. `PostDetailActivity` does the same
   directly on `ivLike` after `renderPost()`.
2. **Pop or not:** `popHeart` first calls `animationsEnabled(view.getContext())`, which reads
   `Settings.Global.ANIMATOR_DURATION_SCALE`. 0 or negative means "no motion" and the method
   returns without touching the view; otherwise it clears any old animation and starts
   `R.anim.heart_pop`.
3. **Button press:** pressing any button styled `PawPoint.Button*` makes the theme's
   `stateListAnimator` run the pressed animator (scale 0.96 over 90 ms); releasing runs the
   default animator (back to 1 over 140 ms). With system animations off both finish instantly.
4. **Release build:** `assembleRelease` loads `local.properties`, fills the `release`
   signing config, runs R8 with `proguard-android-optimize.txt` + `proguard-rules.pro`, then
   packages and signs `app-release.apk`. `lintVitalRelease` runs as part of the build.

## Tests
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Result: **151 local JUnit tests pass in 23 suites, 0 failures.** Stage 9 adds
  `MotionUtilsTest` (2 tests): scale 1 / 0.5 / 10 enable motion, scale 0 and -1 disable it.
- `lintDebug` passes with the same pre-existing warnings as before.
- Local tests cannot check how an animation feels, whether a dark colour is readable, or
  whether R8 broke a runtime path. Those need a phone.

## Still needs a phone check
- Heart pop on the feed and detail with system animations on; nothing visible when they are
  off (Settings → Accessibility → Remove animations).
- Button squish on primary, outlined and Material buttons; card action buttons stay still.
- Settings → Theme: light, dark and system on Home, Explore, Guide, Community, My Pets and
  every sub-screen; no unreadable text or white flashes.
- Install `app\build\outputs\apk\release\app-release.apk` on a phone: it opens, signs in
  (email + Google), reminders/OCR/prices/community/maps all work - this is the R8 runtime
  check that local tests cannot do. Note the APK is about 48.8 MB because ML Kit's text
  model is bundled.

## Try it yourself
1. Change `heart_pop.xml` so the heart grows to 1.6 instead of 1.3, rebuild, and like a
   post. What number would you edit, and where does that number live?
2. Open Settings on your phone, turn "Remove animations" on, then like a post in PawPoint.
   The heart still changes colour but does not bounce. Find the one `if` in `MotionUtils` that
   makes that happen.
3. Open `app/proguard-rules.pro` and remove the `data/remote` keep line, then run
   `assembleRelease`. Think about what Gson would do with a renamed field the next time
   Explore loads places - why is that rule there?
