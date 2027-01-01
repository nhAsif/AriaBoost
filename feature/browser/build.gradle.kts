plugins {
    id("ariaboost.android.library")
    id("ariaboost.compose")
}

android {
    namespace = "com.ariaboost.app.feature.browser"
}

dependencies {
    implementation(project(":common:ui"))
    implementation(project(":common:utils"))
    api(project(":component:browser"))
    api(project(":component:adblock"))
    api(project(":component:userscript"))
    implementation(project(":component:settings"))
    implementation(project(":component:downloads"))
    implementation(project(":feature:reader"))
    implementation(project(":feature:textviewer"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.zxing.core)
    implementation(libs.kotlinx.serialization.json)
}
