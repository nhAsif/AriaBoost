plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
}

android {
    namespace = "app.ariaboost.feature.settings"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":common:utils"))
    implementation(project(":component:settings"))
    implementation(project(":component:engine"))
    implementation(project(":component:system"))
    implementation(project(":integration:download-engine"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
