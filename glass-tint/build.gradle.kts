// The reader itself, without Compose: a StateFlow any Kotlin consumer can collect.
//
// Every target the Compose stack has, so a consumer calls it from commonMain. Only iOS reads a real
// value; elsewhere the platform has no such setting and the answer is null.
plugins {
    alias(wip.plugins.kotlinMultiplatform)
    alias(wip.plugins.androidKotlinMultiplatformLibrary)
    id("io.github.youndie.sborka.kmp")
    id("io.github.youndie.sborka.lint")
    // Mutation testing (kaputt, through sborka): nothing is instrumented until `mutationTest` is named;
    // then the lines changed since origin/main are.
    id("io.github.youndie.sborka.mutation")
    // Every push to main publishes <version>.<run> to the snapshot repository.
    id("io.github.youndie.sborka.publish")
}

kotlin {
    explicitApi()

    // The public API is pinned: `api/` is the committed dump, and `check` fails on a change to it
    // that was not recorded with `updateKotlinAbi`.
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation {}

    jvm()

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    iosArm64()
    iosSimulatorArm64()

    android {
        namespace = "io.github.youndie.glasstint"
        compileSdk {
            version =
                release(
                    libs.versions.android.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.android.compileSdkMinor
                            .get()
                            .toInt()
                }
        }
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
    }

    sourceSets {
        commonMain.dependencies {
            api(wip.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// THE iOS TESTS RUN ON A BOOTED SIMULATOR, NOT A STANDALONE SPAWN. Kotlin/Native's default spawns
// the test binary outside the simulator's launchd, where there is no notifyd: every notify_* call
// answers NOTIFY_STATUS_OPT_DISABLE, and the change-notification tests would test nothing.
// `scripts/test-simulator.sh` creates the repository's own simulator if needed and boots it;
// `-Pglasstint.simulator=<name>` picks another.
val testSimulator = providers.gradleProperty("glasstint.simulator").orElse("glass-tint-test")

// Only a Mac has simulators. Elsewhere the iOS test tasks are skipped by the Kotlin plugin, and so is
// this one: a release built on Linux (sborka's `central.yaml`) still runs `check`.
val bootTestSimulator =
    tasks.register<Exec>("bootTestSimulator") {
        description = "Creates if needed and boots the simulator the iOS tests run on."
        val onMac = System.getProperty("os.name").startsWith("Mac")
        onlyIf("simulators exist only on macOS") { onMac }
        commandLine(rootProject.file("scripts/test-simulator.sh").absolutePath)
        environment("GLASSTINT_SIMULATOR", testSimulator.get())
    }

tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    dependsOn(bootTestSimulator)
    standalone.set(false)
    device.set(testSimulator)
}
