plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
}

android {
    namespace = "com.ariaboost.app.feature.textviewer"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":common:utils"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
