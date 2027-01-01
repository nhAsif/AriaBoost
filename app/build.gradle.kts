plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.ariaboost.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ariaboost.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        ndk {
            // Only the prebuilt arm64-v8a libaria2c.so is bundled in v1.0.
            // Add armeabi-v7a / x86_64 binaries and enable splits.abi when packaging multi-ABI builds.
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Sign release builds with debug key for local testing when no keystore is configured.
            signingConfig = signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        jniLibs {
            // Android must extract libaria2c.so into nativeLibraryDir so it can be executed.
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/*.kotlin_module",
                "kotlin/**",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(project(":common:utils"))
    implementation(project(":common:ui"))
    implementation(project(":component:engine"))
    implementation(project(":component:settings"))
    implementation(project(":component:downloads"))
    implementation(project(":component:system"))
    implementation(project(":component:scheduler"))
    implementation(project(":component:extractors"))
    implementation(project(":component:browser"))
    implementation(project(":component:adblock"))
    implementation(project(":component:userscript"))
    implementation(project(":component:sdk"))
    implementation(project(":integration:download-engine"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:details"))
    implementation(project(":feature:downloads"))
    implementation(project(":feature:scheduler"))
    implementation(project(":feature:grabber"))
    implementation(project(":feature:browser"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.layout)
    implementation(libs.androidx.compose.material3.adaptive.navigation)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}

tasks.register("checkApkSize") {
    group = "verification"
    description = "Fails if any release APK exceeds 15 MB and warns above 12 MB."
    dependsOn("assembleRelease")
    doLast {
        val apkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile
        val apks = apkDir.listFiles { file -> file.extension == "apk" }.orEmpty()
        require(apks.isNotEmpty()) { "No release APKs found in $apkDir" }
        val hardLimitBytes = 15L * 1024L * 1024L
        val warnLimitBytes = 12L * 1024L * 1024L
        apks.forEach { apk ->
            val mb = apk.length().toDouble() / (1024.0 * 1024.0)
            println("APK ${apk.name}: %.2f MB".format(mb))
            if (apk.length() > hardLimitBytes) {
                throw GradleException("${apk.name} exceeds the 15 MB hard limit (%.2f MB)".format(mb))
            } else if (apk.length() > warnLimitBytes) {
                logger.warn("WARNING: ${apk.name} exceeds the 12 MB working target (%.2f MB)".format(mb))
            }
        }
    }
}
