plugins {
    id("ariaboost.android.library")
    id("ariaboost.unit.test")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.ariaboost.component.engine"
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
}
