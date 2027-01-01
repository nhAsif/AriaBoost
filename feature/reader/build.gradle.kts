plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
    id("ariaboost.unit.test")
}

android {
    namespace = "com.ariaboost.app.feature.reader"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":common:utils"))
    implementation(project(":component:browser"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
