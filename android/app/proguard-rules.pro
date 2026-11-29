# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dwyanelin.dwyanebot.**$$serializer { *; }
-keepclassmembers class com.dwyanelin.dwyanebot.** {
    *** Companion;
}
-keepclasseswithmembers class com.dwyanelin.dwyanebot.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# AndroidX Security Crypto / Tink
-dontwarn com.google.crypto.tink.**
-keep class com.google.crypto.tink.** { *; }
