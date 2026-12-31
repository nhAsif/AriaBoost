plugins {
    id("ariaboost.android.library")
    id("ariaboost.unit.test")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.ariaboost.integration.downloadengine"
}

dependencies {
    api(project(":component:downloads"))
    api(project(":component:engine"))
    api(project(":component:settings"))
    implementation(project(":common:utils"))
    implementation(libs.kotlinx.coroutines.android)
}
