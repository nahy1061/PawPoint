# Stage 8 learning notes: Community and price board

## What this stage does
- **Price board (`fragment/PriceBoardFragment`, `fragment_price_board.xml`):** Explore's
  Prices tab is now live. It shows user-reported shop prices for the active Explore city,
  cheapest per kg first. Each card shows price per kg, item, brand, shop, city, weight, paid
  amount and report date. A price older than 60 full days gets an **Old price** badge. Rows
  without a date or valid fields are skipped. While the active Explore city is unknown, the tab
  asks the user to pick a city.
- **Add price (`AddPriceActivity`, `activity_add_price.xml`):** a form with item, brand, weight
  in kg, price in PKR, shop and date. Weight and price must be positive (up to 1000 kg and
  PKR 10,000,000, at most 2 decimals). The date picker only allows today or the past. Invalid
  fields show errors; the form survives rotation; offline saving is blocked with a message.
  After a successful save, the price board reloads.
- **Delete own price:** only the report's owner sees the delete button. Tapping it opens a
  confirmation dialog, then deletes the Firestore row and reloads the list.
- **Explore tab integration (`ExploreFragment`, `fragment_explore.xml`, `MainActivity`,
  `HomeFragment`):** the price board is a child fragment inside `price_board_container`. The
  Places tab and Prices tab switch cleanly. On Prices, Places-only controls (radius spinner,
  map/list toggle, toolbar search/sort/refresh/add) are hidden, and any open search is collapsed
  without losing the typed filter. Home's **Cheapest food** card opens Explore on Prices.
- **Community feed (`CommunityFragment`, `fragment_community.xml`, `PostAdapter`):** the
  bottom Community tab loads visible posts from Firestore (`hidden == false`). It has category
  tabs (All, Advice, Questions, Experiences, Adoption stories, Saved), pet-type and city
  spinners, and a toolbar Refresh. Cards show a colour-coded category tag, optional
  **Vet verified** badge, username and city, text, pet tag, relative time, a clickable heart
  with like count and a three-dot menu (save/remove from saved, edit/delete own post, report).
  The heart fills rose when liked; saving has no separate icon on the card. Saved posts are
  stored locally on the phone per signed-in uid. A floating `+` button opens the composer.
- **Feed and detail likes (`CommunityRepository.loadVisiblePosts`, `CommunityFragment.onToggleLike`,
  `PostDetailActivity.toggleLike`):** the feed loads the signed-in user's like document for each
  visible post and returns the liked ids with the posts. Tapping a heart changes it immediately
  (optimistic update), blocks repeat taps while in flight, and rolls back with a toast if the
  Firestore transaction fails. Detail does the same using the post's `likeBusy` guard.
- **Own-post edit/delete (`NewPostActivity.intentForEdit`, `CommunityRepository.updatePost/deletePost`,
  `PostDetailActivity.onPrepareOptionsMenu`):** only the author sees **Edit post** and
  **Delete post** in the card and detail overflow menus. Edit reuses the composer with prefilled
  category, pet type, city and text; saving writes only the four content fields. Delete asks for
  confirmation, removes the post, clears its local saved id, and refreshes/removes the UI.
  Hidden own posts can be deleted but not edited.
- **New post (`NewPostActivity`, `activity_new_post.xml`):** text-only composer with category,
  pet type, city and optional detected/browsed city prefill. A health note says advice is not
  medical advice and **Needs vet review**. The form says posts are public and asks users not to
  share personal contact or private medical details. The draft and spinner choices survive
  rotation. The same activity handles edit mode with an edit title, **Save changes** button and
  `updatePost` call.
- **Post detail (`PostDetailActivity`, `activity_post_detail.xml`, `CommentAdapter`):** full
  post with its coloured category tag and a forum-style icon action row: heart (Like/Liked),
  bookmark (Save/Saved) and flag (Report). The heart fills rose when liked and the bookmark fills
  green when saved. The toolbar overflow offers edit/delete for the post's author (editing
  refreshes the detail when it returns). It also has a comments list with
  loading/empty/error/Retry states and a comment composer. Comments are newest last. A user can
  delete only their own comments after a confirmation. A report asks for a reason. On the third
  report the post is hidden; the author can still open it and sees a notice, but likes and
  comments are disabled. Other readers no longer get it from the feed.
- **Shared Guide follow-up:** the Guide dashboard no longer has pet-type tabs. One shared pet
  care guide, seven-item checklist (`first_week:General:*`) and one shared cost calculator scope
  (`GuidePlanRules.SHARED_COST_TYPE`) are shown for everyone. The plan form still chooses a pet
  type and saves the last built type in `AppPrefs`; every plan estimate uses the shared
  calculator amounts. This change is documented here because it was requested after Stage 8 was
  built.
- **Offline behavior:** reads use Firestore's offline cache when the phone is offline and show
  an offline note. All Stage 8 writes (price, post, comment, like, report, delete) check
  `NetworkUtils.isOnline` first and show an offline message instead of queueing quietly.
- **Security rules (`firestore.rules`):** the rules were rewritten for the exact price, post,
  comment, like and report shapes and for the transaction rules described below.

## Concepts used
| Concept | Where in the code | Why |
|---|---|---|
| Pure price rules | `util/PriceBoardRules`, tested in `PriceBoardRulesTest` | Parsing money/weight, checking dates, calculating price per kg, sorting and the 60-day old badge are plain Java. They can be tested quickly on the computer, and the form, repository and adapter all use the same rules. |
| Price per kg calculation | `PriceBoardRules.pricePerKg`, `PriceReportAdapter.onBindViewHolder` | Shops sell different pack sizes, so the list compares `price / weightKg` (for example PKR 600 for 5 kg is PKR 120/kg). Ties use the newer report date, then item/brand so the order is predictable. |
| Local calendar-day dates | `PriceBoardRules.localDayStart/isValidReportDate/isOld` | A date without a time means "that calendar day". Comparing local midnights allows today and rejects tomorrow, and "old" means more than 60 full days before today (exactly 60 days old is not old yet). |
| Child fragment controlled by its parent | `ExploreFragment.attachPriceBoard/updateOriginUi/updateTabContent`, `PriceBoardFragment.setCity/setActive` | Explore already knows the active city and tab. It pushes the city into the child and tells it when Prices becomes visible, so the child does not need its own city spinner or duplicate origin logic. |
| Activity result for refresh | `PriceBoardFragment.addLauncher`, `AddPriceActivity` result code | The price board starts Add Price and reloads only when the form finishes with `RESULT_OK`. This is a simple way to tell the previous screen that data changed. |
| Offline reads and blocked writes | `PriceBoardRepository.source`, `CommunityRepository.source`, `NetworkUtils.isOnline` | Firestore reads use `Source.SERVER` online and `Source.CACHE` offline. Firestore security rules only work on the server, so offline writes are refused in the app with a clear message instead of pretending to save. |
| Firestore transactions | `CommunityRepository.toggleLike`, `reportPost` | A like or report changes two documents (the child document and the parent post's count). A transaction reads both, calculates the new values, and writes them together. Another phone cannot slip in between the read and the write. |
| One like/report document per user | Collection `posts/{id}/likes/{uid}` and `.../reports/{uid}`, rules `likeIncrement`/`reportIncrement` | The document id is the user's uid. A user can create at most one like and one report per post. The rules check both the child document and the parent post in the same commit using `exists`, `existsAfter` and `getAfter`. |
| Rules as the real gate | `firestore.rules` helpers `samePostContent`, `authorEdit`, `likeIncrement`, `likeDecrement`, `reportIncrement`, `validPost`, `validPrice` | The app checks inputs to give friendly errors, but a user can bypass the app. Rules repeat the limits: `authorEdit` allows only the author's visible post to change text/category/petType/city while counters and protected fields stay fixed; like/report updates allow only the exact counter changes, likes are +1/-1, reports are +1 up to 3, and the third report sets `hidden = true`. Delete is allowed only for the author. |
| Optimistic UI and rollback | `CommunityFragment.onToggleLike`, `PostDetailActivity.toggleLike`, `likeBusyIds` / `likeBusy` | Waiting for a network transaction before moving the heart feels slow. The app updates the heart and count first, guards against double taps, uses the transaction result as the truth, and restores the previous state with a toast if it fails. |
| Loading feed like state | `CommunityRepository.loadVisiblePosts` (`Tasks.whenAllComplete` on per-post like reads) | A like is stored as `posts/{id}/likes/{uid}`. Loading one document per visible post is simple and needs no collection-group index or wildcard rule. `whenAllComplete` waits for all reads and treats a missing/failed like read as "not liked" so the feed still appears. |
| Reusing a composer for edit | `NewPostActivity.intentForEdit`, `editMode`, `updatePost`, `editPostLauncher` | One form keeps create and edit validation identical. Extra intent fields prefill the post; `RESULT_OK` tells detail to reload, and the feed already reloads on resume. |
| Activity result for refresh | `PostDetailActivity.editPostLauncher`, `PriceBoardFragment.addLauncher` | The detail screen needs to know an edit succeeded. `ActivityResultLauncher` refreshes only when the form returns `RESULT_OK`, not when the user cancels. |
| Hard delete and orphaned subcollections | `CommunityRepository.deletePost`, `firestore.rules` `posts` delete rule | Deleting a Firestore document does not delete its `comments`, `likes` or `reports` subcollections. Those documents become unreachable from the app because rules check the parent post exists. No recursive cleanup is implemented. |
| Shared Guide scopes | `GuidePlanRules.SHARED_GUIDE_TYPE`, `sharedFirstWeekKeys`, `SHARED_COST_TYPE`, `GuideFragment`, `GuidePlanActivity.renderPlan` | Shared tasks and costs need stable keys that do not depend on a pet type, so the keys use `General` for checklist ticks and `Other` for saved calculator amounts. Plans still keep their own pet-type checklist keys and remember the last built type in `AppPrefs`. |
| Hidden post visibility | `posts` read rule, `CommunityRepository.loadVisiblePosts`, `PostDetailActivity.renderPost` | The feed query asks for `hidden == false`. The rule allows hidden posts to be read only by their author. After the third report the post leaves other users' feeds; the author can still read it in detail with actions disabled. |
| Local saved posts | `AppPrefs.getSavedPostIds/setPostSaved`, `CommunityFragment.onToggleSave` | A saved post is only the post id in this phone's SharedPreferences (`pawpoint_prefs`, key `saved_posts_<uid>`). Nothing is uploaded to Firestore, so saves do not follow the account to another phone and disappear if app data is cleared. The Saved tab filters the loaded feed by these ids. A defensive copy of the id set is returned, and ids are namespaced per uid so accounts on the same phone do not share saved lists. |
| Colour-coded category tags | `CommunityFormat.categoryBackgroundRes/categoryTextColorRes/applyCategoryTag`, used by `PostAdapter` and `PostDetailActivity` | Each category tag uses its own soft tag colour from `colors.xml` and `values-night/colors.xml` (Advice sage, Questions honey, Experiences peach, Adoption stories rose). One helper decides the background and readable text colour, so the feed and detail screen always match and dark mode switches automatically. |
| Client-side feed filters | `util/CommunityRules.filterAndSort`, `CommunityFragment.render` | The feed loads the visible posts once, then category, pet, city and Saved filters run on the list already in memory. Hidden posts are always excluded. Newest posts come first, with id as a tie-breaker. |
| Rotation state | `AddPriceActivity` and `NewPostActivity` `onSaveInstanceState`; `CommunityFragment` `STATE_*`; `PostDetailActivity.loadAll` | Spinners and typed fields are lost when views are recreated, so the screens save their important inputs and filters explicitly. Post detail re-reads the post and comments from Firestore/cache after recreation. |
| Shared formatting helpers | `util/CommunityFormat`, `CommunityReportDialog` | Category/pet labels, author lines, like counts, relative time and the report dialog are used by more than one screen, so they live in one place and keep copy out of Java. |

## How the data flows
1. **Show the price board:** Explore resolves its active city and calls
   `PriceBoardFragment.setCity(city)`. When the user opens Prices, `setActive(true)` calls
   `PriceBoardRepository.loadByCity`. The repository queries `prices where city == city`,
   parses rows defensively, keeps only displayable rows and sorts with
   `PriceBoardRules.visibleSorted`. The adapter shows price per kg, details, date and the Old
   badge.
2. **Add a price:** `AddPriceActivity.save` validates all fields with `PriceBoardRules`. The
   repository fills `ownerUid`, normalises the city, sets `createdAt` and `updatedAt` to the
   same timestamp, and adds the exact Firestore fields. The activity finishes with `RESULT_OK`;
   the price board reloads. The `prices` rules reject any missing/extra field, wrong owner,
   invalid number range, future-looking date, or changed owner/createdAt.
3. **Delete a price:** the adapter shows the delete button only when `report.isOwnedBy(uid)`.
   After confirmation, `PriceBoardRepository.deletePrice` checks the owner again, deletes the
   row and reloads. Rules also allow delete only for the row's owner.
4. **Load and filter Community:** opening the tab calls
   `CommunityRepository.loadVisiblePosts`, which queries `posts where hidden == false` using
   the server online or cache offline. Each document is parsed into a `Post` and checked with
   `CommunityRules.isDisplayablePost`. `CommunityFragment.render` then applies category/pet/city
   and saved-only filters through `CommunityRules.filterAndSort` and submits the result to
   `PostAdapter`.
5. **Create a post:** `NewPostActivity` checks category, pet type, city (from the supported
   list) and text length. `CommunityRepository.createPost` uses the signed-in uid and
   `CommunityRules.username(session.getName())` (trimmed, max 40, fallback "Pet friend" — never
   email). It writes zero counters, `hidden = false` and `vetVerified = false`. The `posts`
   create rule requires those exact values and the signed-in uid.
6. **Like or report from detail:** `PostDetailActivity` loads the post, then separately loads
   whether the current uid has a like/report document. Like calls `toggleLike`, which runs a
   transaction: if the like doc exists it deletes it and subtracts 1; otherwise it creates it
   and adds 1. Report validates the reason and runs a transaction that refuses the author,
   hidden posts and duplicate reports, adds a report doc, adds 1 to `reportCount` and sets
   `hidden = (reportCount >= 3)`. The UI updates the count/buttons from the transaction result.
7. **Comments:** `loadComments` queries comments ordered by `createdAt`, limited to 200.
   `sendComment` creates a comment document with the public username and current time, then
   appends it locally. `deleteComment` deletes a comment after confirming; the adapter shows the
   delete button only for `CommunityRules.canDeleteComment`. Rules allow create only on a
   visible post and delete only for the comment's author.
8. **Like from the feed:** `loadVisiblePosts` first loads the visible posts, then starts one
   like-document read per post and returns `onSuccess(posts, likedPostIds)`. `CommunityFragment`
   paints the heart immediately on tap. `toggleLike` still runs the same Firestore transaction
   as detail; the callback either confirms the server count or rolls the heart back.
9. **Edit or delete an own post:** the adapter/detail menu shows those actions only when
   `CommunityRules.canEditPost` or `canDeletePost` returns true. Edit opens `NewPostActivity`
   with the post id and current fields; `updatePost` sends only the four editable fields. Delete
   confirms, calls `deletePost`, clears the local saved id, and updates or closes the screen.
   The rules check ownership again on the server.
10. **Shared Guide:** `GuideFragment` reads `sharedFirstWeekKeys` and `SHARED_COST_TYPE` instead
    of a selected pet-type tab. `GuidePlanActivity` still builds a pet-type checklist and saves
    that pet type with `prefs.setGuidePetType`; its estimate reads the shared calculator amounts.

## Security rules and why they matter
- **`prices/{priceId}`:** sign-in required to read. Create requires `ownerUid == auth.uid`,
  `updatedAt == createdAt`, exact keys and valid bounds for weight, price, lengths and date.
  Update requires the same owner, same `createdAt` and a valid full document. Delete requires
  the same owner. The app never sends fields like `vetVerified` here, and `hasOnly` rejects
  them.
- **`posts/{postId}`:** create needs `authorUid == auth.uid`, zero like/report counts,
  `hidden == false` and `vetVerified == false`; the exact schema is checked. Update first
  checks the full new document. It is allowed in either of these cases:
  - `authorEdit`: the signed-in user is the author, the post was visible and stays visible,
    like/report counts do not change, and authorUid, username, createdAt and vetVerified stay
    fixed. `validPost` limits the changed content to valid text/category/petType/city fields.
  - `samePostContent` (author, username, text, category, pet type, city, createdAt,
    vetVerified must not change) plus exactly one transaction case:
    - `likeIncrement`: post was not hidden, like count +1, report count unchanged, the current
      uid's like doc did not exist before and exists after the commit.
    - `likeDecrement`: post was not hidden and had at least one like, like count -1, report
      count unchanged, the like doc existed before and is gone after.
    - `reportIncrement`: reporter is not the author, post was not hidden, like count
      unchanged, report count +1 (never above 3), `hidden` equals `reportCount >= 3`, and the
      reporter's report doc did not exist before and exists after.
  Delete is allowed only when `resource.data.authorUid == request.auth.uid`. The console owner
  can still edit or delete any post, including setting `vetVerified = true` or `hidden`.
- **`likes/{uid}` and `reports/{uid}`:** child writes must match the signed-in uid and exact
  keys. The like create rule checks the parent is visible and its like count rose by 1; delete
  checks it fell by 1. The report create rule checks the parent is visible, the reporter is not
  the author, the count rose by 1 to at most 3 and `hidden` matches the count. Reports are
  create-only and can only be read by their own author; likes are readable by signed-in users.
- **`comments/{commentId}`:** read needs sign-in and either a visible parent post or a parent
  authored by the reader. Create needs sign-in, exact keys, own uid, non-empty text up to 1000
  characters, non-empty username up to 40, and a visible parent. Update is false; delete is
  allowed only when `resource.data.authorUid == request.auth.uid`.

## Tests and what they cover
- Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain --no-daemon`.
- Result: **`assembleDebug` succeeds; 149 local JUnit tests pass in 22 suites, 0 failures.**
- Stage 7 ended at 130 tests in 20 suites. Stage 8 originally added **17 tests in 2 new suites**:
  - `PriceBoardRulesTest` (8): strict positive decimal parsing (blanks, zero, negatives,
    scientific notation, too many decimals, over max), price per kg and invalid inputs, future
    date rejection, the 60-day old boundary (60 days is not old, 61 is), missing date/bad fields
    being skipped, cheapest-per-kg sorting with invalid rows removed, equal-price tie using the
    newer report, and text length limits.
  - `CommunityRulesTest` now has 10 tests: username cleaning, truncation and fallback;
    canonical categories and pet types; draft validation; text limits; report reason
    validation; hiding at 3 reports; author-only comment deletion; author-only edit/delete
    (including hidden post rules); owner/hidden/blank report restrictions; feed filtering by
    category/pet/city/saved, newest-first sorting and hidden posts being excluded even when
    their id is saved.
  - `GuidePlanRulesTest` now has 13 tests: the original 12 plus one for the seven
    `first_week:General:*` shared Guide keys having no pet-specific item.
- These are local JUnit tests only. They do not run Firebase or prove the Firestore rules
  deploy correctly. Still need a physical-device and Firebase console check: publish the rules;
  online create/read/update/delete for prices/posts/comments/likes/reports, including author
  edit/delete and deleting a post's orphaned child documents; the third report hiding a post
  for other accounts while the author still sees it; feed/detail like toggles and rollback;
  offline cache reads and write-block messages; floating `+` placement; Add Price/New Post/Edit
  Post keyboard, rotation and small screen; shared Guide layout with no pet tabs; dark mode and
  accessibility.

## Three small exercises (simple English)
1. **Add a cheaper 4 kg pack.** In `PriceBoardRulesTest.visibleSortedCheapestPerKgFirstAndSkipsInvalidRows`,
   add a report `D food` with weight `4` kg, price `800`, dated `daysAgo(3)`. Update the
   expected size and order. Hint: calculate `price / weight` for C, D, B and A first. Then read
   `PriceBoardRules.pricePerKg` and `visibleSorted` and explain in two sentences why sorting by
   total price would give the wrong order.
2. **Make the tie order predictable.** In `CommunityRulesTest`, add a test with two visible posts
   that have the same `createdAt`, for example ids `"z"` and `"a"`, and assert the order from
   `CommunityRules.filterAndSort`. Read the comparator at the end of `CommunityRules` and
   explain why a tie-breaker is useful when two posts share the same timestamp.
3. **Trace one report through three layers.** Do not write new code for this one. Read
   `PostDetailActivity.report`, `CommunityRepository.reportPost`, and the `posts` /
   `reports` rules (`reportIncrement` and the `reports/{uid}` create rule). In your own words,
   explain: (a) what the transaction reads before writing, (b) which two documents it writes,
   and (c) why the app cannot just set `hidden = true` by itself on the first report. Then
   explain why the UI still checks `reportedByMe` and hides the report button even though the
   rules already block duplicates.
