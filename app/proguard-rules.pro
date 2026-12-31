# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.ariaboost.core.engine.**$$serializer { *; }
-keepclassmembers class app.ariaboost.core.engine.** {
    *** Companion;
}
-keepclasseswithmembers class app.ariaboost.core.engine.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp uses optional platform reflection
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
