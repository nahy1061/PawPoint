# Stage 0 learning notes

## What this stage did
- Moved the rules (`AGENTS.md`), `docs/` and `design/` to the project root.
- Saved the current Assignment 2/3 work in git as a starting point.
- Tagged that point `a3-submission` and created the `redesign` branch.
- Checked that the project still builds and the unit tests pass.

## Concepts used
| Concept | Where | Why |
|---|---|---|
| Git commit | `git commit` | Saves a snapshot of the project so we can always go back. |
| Git tag | `a3-submission` | A name for a fixed snapshot (the old assignment). |
| Git branch | `redesign` | A separate line of work, so the old `main` stays safe. |
| Gradle build | `gradlew assembleDebug` | Turns Java + XML into an installable app (APK). |
| Unit test | `ValidatorsTest` | Runs plain Java checks on the computer, no phone needed. |

## The three git commands explained simply
- A **commit** is like a save point in a game. If something breaks later, you can go back.
- A **tag** is a sticky label on one save point. Here it marks "this is what we submitted for A3".
- A **branch** is a new path that starts from a save point. Changes on `redesign` do not touch `main`.

## Small exercises (try them yourself)
1. Run `git log --oneline` and find the Stage 0 commit. What is the short code (hash) of the commit?
2. Run `git tag` and `git branch`. Which branch has a `*` next to it? What does that mean?
3. Open `app/src/main/res/values/colors.xml`, change one colour (for example `pp_primary`), then run `.\gradlew.bat assembleDebug`. Did it still build? Undo it with `git checkout -- app/src/main/res/values/colors.xml`.
