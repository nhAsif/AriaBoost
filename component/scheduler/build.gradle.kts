plugins {
    id("ariaboost.android.library")
    id("ariaboost.unit.test")
}

android {
    namespace = "com.ariaboost.app.component.scheduler"
}

dependencies {
    implementation(project(":common:utils"))
    implementation(project(":component:settings"))
    implementation(project(":component:downloads"))
    implementation(project(":component:system"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
