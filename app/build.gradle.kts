import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propName)?.takeIf { it.isNotBlank() }
        ?: (findProperty(propName) as? String)?.takeIf { it.isNotBlank() }

val releaseStorePath = signingValue("ANDROID_KEYSTORE_PATH", "storeFile")
val releaseStoreFile = releaseStorePath?.let { rootProject.file(it) }?.takeIf { it.isFile }
val releaseStorePassword = signingValue("ANDROID_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("ANDROID_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("ANDROID_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null
val allowDebugSigning = (findProperty("allowDebugSigning") as? String)?.toBoolean() == true

val hasArm32Aria2 = file("src/main/jniLibs/armeabi-v7a/libaria2c.so").isFile

android {
    namespace = "com.ariaboost.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ariaboost.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        if (!hasArm32Aria2) {
            ndk {
                // Only arm64-v8a libaria2c.so is currently bundled.
                // Once armeabi-v7a/libaria2c.so is placed in src/main/jniLibs/armeabi-v7a/,
                // splits.abi below automatically emits arm64-v8a, armeabi-v7a, and universal APKs.
                abiFilters += listOf("arm64-v8a")
            }
        }
    }

    if (hasArm32Aria2) {
        splits {
            abi {
                isEnable = true
                reset()
                include("arm64-v8a", "armeabi-v7a")
                isUniversalApk = true
            }
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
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
            signingConfig = when {
                hasReleaseSigning -> signingConfigs.getByName("release")
                allowDebugSigning -> {
                    logger.warn("WARNING: Signing release build with debug key because -PallowDebugSigning=true was set.")
                    signingConfigs.getByName("debug")
                }
                else -> null
            }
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
