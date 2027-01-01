plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
    id("ariaboost.unit.test")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.ariaboost.app.feature.settings"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":common:utils"))
    implementation(project(":component:settings"))
    implementation(project(":component:engine"))
    implementation(project(":component:system"))
    implementation(project(":component:sdk"))
    implementation(project(":integration:download-engine"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)
}
