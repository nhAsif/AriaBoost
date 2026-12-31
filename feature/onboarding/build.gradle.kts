plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
}

android {
    namespace = "com.ariaboost.app.feature.onboarding"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":component:settings"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
