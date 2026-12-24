# Keep Gson data models for JW Mediator API responses
-keep class pl.sergiuszmalcew.jwvideo.data.** { *; }
-keepclassmembers class pl.sergiuszmalcew.jwvideo.data.** { *; }

# Gson generic signatures & annotations
-keepattributes Signature
-keepattributes *Annotation*

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Google Cast SDK
-keep class pl.sergiuszmalcew.jwvideo.cast.CastOptionsProvider { *; }
-keep class com.google.android.gms.cast.** { *; }
-dontwarn com.google.android.gms.cast.**
