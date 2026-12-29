# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dwyanelin.voiceshortcuts.**$$serializer { *; }
-keepclassmembers class com.dwyanelin.voiceshortcuts.** {
    *** Companion;
}
-keepclasseswithmembers class com.dwyanelin.voiceshortcuts.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# AndroidX Security Crypto / Tink
-dontwarn com.google.crypto.tink.**
-keep class com.google.crypto.tink.** { *; }
