# Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
# ProGuard / R8 release rules for Retrofit, Moshi, Room, and Coroutines.

-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Retrofit
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn kotlin.Unit
-dontwarn retrofit2.Platform$Java8

# Moshi codegen adapters
-keepclassmembers class com.example.core.network.** { *; }
-keep class com.example.core.network.**JsonAdapter { *; }

# Room entities
-keep class com.example.data.local.** { *; }

# Strip verbose/debug Android Log calls in minified release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
