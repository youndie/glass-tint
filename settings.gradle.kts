pluginManagement {
    repositories {
        maven("https://reposilite.kotlin.website/snapshots") {
            content { includeGroupAndSubgroups("io.github.youndie") }
        }
        google {
            content {
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
                includeGroupAndSubgroups("androidx")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("io.github.youndie.sborka.settings") version "0.5.0.157"
}

rootProject.name = "glass-tint-root"

include(":glass-tint")
include(":glass-tint-compose")
