plugins {
    id("ariaboost.android.library")
    id("ariaboost.unit.test")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.ariaboost.app.component.userscript"
}

dependencies {
    implementation(project(":common:utils"))
    api(project(":component:settings"))
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.androidx.webkit)
}
