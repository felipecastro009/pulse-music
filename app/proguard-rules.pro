# Pulse Music — R8 / ProGuard rules

# Keep Kotlin Serialization generated serializers & companion objects
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.resonance.music.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.resonance.music.** { *; }
-keepclassmembers class com.resonance.music.** {
    *** Companion;
}
-keepclasseswithmembers class com.resonance.music.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep NewPipe Extractor & Rhino JS engine used for YouTube signature/cipher extraction
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.schabi.newpipe.**
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn javax.naming.**
-dontwarn javax.annotation.**
-dontwarn org.jsoup.**

# Keep OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep Media3 reflection classes
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
