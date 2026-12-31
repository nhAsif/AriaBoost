plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
}

android {
    namespace = "com.ariaboost.app.feature.grabber"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":common:utils"))
    implementation(project(":component:downloads"))
    implementation(project(":component:extractors"))
    implementation(project(":component:settings"))
    implementation(project(":integration:download-engine"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)
}
