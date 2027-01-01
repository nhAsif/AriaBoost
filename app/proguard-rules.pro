# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ariaboost.app.component.engine.**$$serializer { *; }
-keepclassmembers class com.ariaboost.app.component.engine.** {
    *** Companion;
}
-keepclasseswithmembers class com.ariaboost.app.component.engine.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ariaboost.app.component.downloads.**$$serializer { *; }
-keepclassmembers class com.ariaboost.app.component.downloads.** {
    *** Companion;
}
-keepclasseswithmembers class com.ariaboost.app.component.downloads.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ariaboost.app.component.sdk.**$$serializer { *; }
-keepclassmembers class com.ariaboost.app.component.sdk.** {
    *** Companion;
}
-keepclasseswithmembers class com.ariaboost.app.component.sdk.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep WebView JS bridge methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Keep exported SDK service
-keep class com.ariaboost.app.component.sdk.DownloaderSdkService { *; }

# OkHttp uses optional platform reflection
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
