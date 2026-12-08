# StreamFlix ProGuard / R8 Optimization Rules

# Keep Room entities, DAOs, and generated database implementation
-keep class com.example.data.model.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer HLS, DASH, Progressive & OkHttp DataSource
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.datasource.okhttp.** { *; }
-dontwarn androidx.media3.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-dontwarn coil.**

# Remove verbose debug Log calls in release builds for better performance
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
