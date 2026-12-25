# Kotlinx Serialization & Ktor
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ukoi.musikoi.data.remote.**$$serializer { *; }
-keepclassmembers class com.ukoi.musikoi.data.remote.** {
    *** Companion;
}

# Ktor / OkHttp / SLF4J optional annotations
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
-dontwarn kotlinx.atomicfu.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Room entities
-keep class com.ukoi.musikoi.data.local.LyricsEntity { *; }
