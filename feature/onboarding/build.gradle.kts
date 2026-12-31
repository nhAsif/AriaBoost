plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
}

android {
    namespace = "app.ariaboost.feature.onboarding"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":component:settings"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
