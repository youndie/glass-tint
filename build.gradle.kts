plugins {
    alias(wip.plugins.kotlinMultiplatform) apply false
    alias(wip.plugins.composeMultiplatform) apply false
    alias(wip.plugins.composeCompiler) apply false
    alias(wip.plugins.androidKotlinMultiplatformLibrary) apply false
    alias(libs.plugins.sborkaKmp) apply false
    alias(libs.plugins.sborkaLint) apply false
    alias(libs.plugins.sborkaMutation) apply false
    alias(libs.plugins.sborkaPublish) apply false
}
