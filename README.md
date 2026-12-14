# glass-tint

Reads the iOS 27 **Liquid Glass** preference — the slider in *Settings › Display & Brightness ›
Liquid Glass*, from **Clear** to **Tinted** — from Kotlin Multiplatform and Compose Multiplatform, and
keeps it current while the user moves the slider.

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

`GlassTint.amount` runs from 0 to 1 in UIKit's own steps of 0.05. `GlassTint.isExplicit` is false
while the user has never touched the slider; the amount is then UIKit's default, 0.5.

Every value is `null` where the setting does not exist: iOS before 27, Android, the JVM, the
browser. The API is the same in `commonMain` everywhere, so no platform check is needed.

## Modules

| Coordinate | What |
|---|---|
| `io.github.youndie:glass-tint` | `SystemGlassTint`, `GlassTint`. Depends on kotlinx-coroutines only. |
| `io.github.youndie:glass-tint-compose` | `rememberSystemGlassTint()`. Adds Compose runtime. |

Targets: `iosArm64`, `iosSimulatorArm64` (the real reader); `jvm`, `android`, `wasmJs` (always `null`).

Snapshots of `main` are published as `<version>.<run>` to `https://reposilite.kotlin.website/snapshots`:

```kotlin
repositories {
    maven("https://reposilite.kotlin.website/snapshots") {
        content { includeGroup("io.github.youndie") }
    }
}
dependencies {
    implementation("io.github.youndie:glass-tint-compose:0.1.0.+")
}
```

## How it works, and what that rests on

Apple publishes no API for this preference. UIKit keeps it in its own defaults suite,
`com.apple.UIKit`, under `UIViewGlassTintAmount`, and after every change posts the Darwin
notification `UIViewGlassTintAmountUpdateNotification`. The library reads that suite through the
public `NSUserDefaults(suiteName:)`, rounds the value the way UIKit's private getter does
(`frinta(v × 20) / 20`), and re-reads on the notification. No private symbol is called.

This was measured, not guessed, in a separate spike: on an iOS 27.0 simulator and an iPhone 17 on
iOS 27.2.1, the value read this way matched UIKit's own private getter at every point of a sweep, and
reached Compose 6–44 ms after the slider moved. Rendering a glass view and sampling its pixels — the
obvious alternative — was worse: it depends on the background, the theme and the accessibility
settings, and on the simulator it could not tell the lower half of the slider apart at all.

**A future iOS may move the setting.** The library then reports the default (0.5, not explicit)
rather than failing. The iOS tests include a canary that writes the setting through UIKit's own
setter on a simulator and requires this library and UIKit's getter to agree, so a move shows up as a
red build on the first new simulator runtime.

## Building

```bash
./gradlew check
```

`check` runs the iOS tests on a booted simulator of the repository's own, `glass-tint-test`, which
`scripts/test-simulator.sh` creates on the newest iOS runtime installed. They cannot run as a
standalone process: without the simulator's launchd there is no notification daemon, and the
change-notification tests would test nothing.

## Licence

MIT
