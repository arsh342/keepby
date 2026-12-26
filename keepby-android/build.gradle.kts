// Top-level build file for KeepBy (com.arsh.keepby).
// AGP 9.5+ enables built-in Kotlin (android.builtInKotlin=true), so do not apply
// org.jetbrains.kotlin.android manually on :app.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room3) apply false
}
