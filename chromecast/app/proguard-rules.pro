# Keep Gson data models for JW Mediator API responses
-keep class com.serhiimaltsev.jwvideo.data.** { *; }
-keepclassmembers class com.serhiimaltsev.jwvideo.data.** { *; }

# Gson generic signatures & annotations
-keepattributes Signature
-keepattributes *Annotation*

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
