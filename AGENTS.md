# Rules for the coding agent
Read before any work: docs/PRODUCT.md, FEATURES.md, ARCHITECTURE.md, SCREENS.md, DESIGN.md, STAGES.md.

1. First inspect the existing project and report what is already built. Reuse working code; do not start over.
2. Do ONE stage from docs/STAGES.md, then stop and wait for the user.
3. Java + XML only. No Kotlin source, no Jetpack Compose, no cross-platform tools.
4. Free services only. Never add anything that needs billing. Ask before adding a library not listed in ARCHITECTURE.md.
5. Do not rewrite files unrelated to the stage.
6. Never invent vets, phone numbers, prices or medical advice. Label sample data "Sample". Mark health text "Needs vet review".
7. Never commit keys, keystores or local.properties.
8. Build and run tests after changes. Say plainly what you could not test.
9. End each stage with: files changed, how to test on the phone, and learning/stageN.md (concepts used, where in the code, why, and 3 small exercises in simple English). Then commit: "Stage N: <summary>".
10. The user is a student who must explain this code. Prefer simple, commented code over clever code.
