plugins {
    id("ariaboost.android.library")
    id("ariaboost.unit.test")
}

android {
    namespace = "com.ariaboost.app.component.settings"
}

dependencies {
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
