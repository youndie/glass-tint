# glass-tint

Reads the iOS **Liquid Glass** preference — *Settings › Display & Brightness › Liquid Glass*, from
**Clear** to **Tinted** — from Kotlin Multiplatform and Compose Multiplatform, and keeps it current
while the user changes it: the slider of iOS 27 and the Clear / Tinted switch of iOS 26.1 to 26.x.

```kotlin
// Compose Multiplatform, from commonMain
val tint by rememberSystemGlassTint()          // State<GlassTint?>
val frost = tint?.amount ?: 0.5f               // 0 = clear … 1 = tinted
```

```kotlin
// Any Kotlin, no Compose
SystemGlassTint.tint.collect { tint -> … }     // StateFlow<GlassTint?>
SystemGlassTint.current()                      // GlassTint? now
```

`GlassTint.amount` runs from 0 (clear) to 1 (tinted):

| | `amount` | never touched (`isExplicit = false`) |
|---|---|---|
| iOS 27 slider | 0 … 1 in UIKit's own steps of 0.05 | 0.5, UIKit's default |
| iOS 26.1–26.x switch | 0 (Clear) or 1 (Tinted) | 0, Clear |

Every value is `null` where the setting does not exist: iOS 26.0 and earlier, Android, the JVM, the
browser. The API is the same in `commonMain` everywhere, so no platform check is needed.

## Modules

| Coordinate | What |
|---|---|
| `io.github.youndie:glass-tint` | `SystemGlassTint`, `GlassTint`. Depends on kotlinx-coroutines only. |
| `io.github.youndie:glass-tint-compose` | `rememberSystemGlassTint()`. Adds Compose runtime. |

Targets: `iosArm64`, `iosSimulatorArm64` (the real reader); `jvm`, `android`, `wasmJs` (always `null`).

From Maven Central:

```kotlin
dependencies {
    implementation("io.github.youndie:glass-tint-compose:0.1.0") // or glass-tint, without Compose
}
```

Snapshots of `main` are published as `<version>.<run>` to `https://reposilite.kotlin.website/snapshots`:

```kotlin
repositories {
    maven("https://reposilite.kotlin.website/snapshots") {
        content { includeGroup("io.github.youndie") }
    }
}
```

## How it works, and what that rests on

Apple publishes no API for this preference. UIKit keeps it in its own defaults suite,
`com.apple.UIKit`, and after every change posts a Darwin notification:

| | key | value | notification |
|---|---|---|---|
| iOS 27 | `UIViewGlassTintAmount` | number 0…1, absent → 0.5 | `UIViewGlassTintAmountUpdateNotification` |
| iOS 26.x | `UIViewGlassLegibilitySetting` | integer, 1 = Tinted, absent → 0 | `UIViewGlassLegibilityUpdateNotification` |

The library reads that suite through the public `NSUserDefaults(suiteName:)`, rounds the iOS 27
value the way UIKit's private getter does (`frinta(v × 20) / 20`), and re-reads on the
notification. No private symbol is called. iOS 27 does not read the iOS 26 key.

This was measured, not guessed, in a separate spike: on an iOS 27.0 simulator and an iPhone 17 on
iOS 27.2.1, the value read this way matched UIKit's own private getter at every point of a sweep, and
reached Compose 6–44 ms after the slider moved. The iOS 26 switch was read off UIKitCore 26.5 and
checked on its simulator: 1 draws regular glass visibly more frosted than 0; 2 draws exactly as 0.
UIKitCore 26.0 has neither the key nor the functions. The switch shipped with iOS 26.1; that 26.1
already uses the 26.5 key is assumed, not checked. Rendering a glass view and sampling its pixels — the
obvious alternative — was worse: it depends on the background, the theme and the accessibility
settings, and on the simulator it could not tell the lower half of the slider apart at all.

**A future iOS may move the setting.** The library then reports the default (0.5, not explicit)
rather than failing. The iOS tests include a canary that writes the setting through UIKit's own
setter on a simulator — the slider's on iOS 27, the switch's on iOS 26 — and requires this library to
follow it, so a move shows up as a red build on the first new simulator runtime.

## Building

```bash
./gradlew check
```

`check` runs the iOS tests on a booted simulator of the repository's own, `glass-tint-test`, which
`scripts/test-simulator.sh` creates on the newest iOS runtime installed;
`-Pglasstint.simulator=<name>` runs them on another, for example one on iOS 26. They cannot run as a
standalone process: without the simulator's launchd there is no notification daemon, and the
change-notification tests would test nothing.

Mutation testing (kaputt, through sborka's `io.github.youndie.sborka.mutation`) is wired on `glass-tint` and does
nothing until `mutationTest` is named:

```bash
./gradlew --no-configuration-cache :glass-tint:mutationTest -Pmutation.targets=jvm
```

It mutates the lines changed since `origin/main`; `-Pmutation.since=<rev>` moves the base. On the JVM the platform
source is `null`, so it reaches the common code only. The first run's survivors are in #3.

## Licence

MIT
