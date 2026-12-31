plugins {
    id("ariaboost.android.library")
}

android {
    namespace = "com.ariaboost.app.component.system"
}

dependencies {
    implementation(project(":common:utils"))
    implementation(project(":component:settings"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
