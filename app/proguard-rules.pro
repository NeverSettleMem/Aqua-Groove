# Keep Media3, Room, OkHttp and Kotlin metadata clean for release builds
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class com.aqua.groove.domain.model.** { *; }
