plugins {
    id("ariaboost.android.library")
}

android {
    namespace = "app.ariaboost.component.system"
}

dependencies {
    implementation(project(":common:utils"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
