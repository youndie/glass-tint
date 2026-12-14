# glass-tint

A small KMP library: the iOS Liquid Glass tint preference (the iOS 27 slider, the iOS 26 switch) as a `StateFlow` (`glass-tint`) and as
Compose state (`glass-tint-compose`). Public repository.

- Code, KDoc, test names, commits and PRs in English. Commits in Conventional Commits.
- The public API is pinned by the ABI dumps in `*/api/`; a change to it is recorded with
  `./gradlew updateKotlinAbi` in the same commit.
- Builds run on the Mac (iOS targets, the simulator). `./gradlew check` is the gate; it boots
  the `glass-tint-test` simulator (`scripts/test-simulator.sh`).
- The finding the library rests on — where UIKit keeps the setting, how it rounds, which notification
  it posts — was measured in a separate spike; the summary is in README.md. Do not replace the
  defaults read with a pixel read or a private symbol call.
- Every push to `main` publishes `<version>.<run>` to the snapshot repository. Maven Central only on
  the owner's explicit word.
