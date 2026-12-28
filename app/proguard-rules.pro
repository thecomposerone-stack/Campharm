# Pharmacy ERP ProGuard / R8 keep rules

# Preserve line numbers for clean stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database & Entities
-keep class androidx.room.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.model.** { *; }
-keep @androidx.room.Dao interface com.example.data.dao.** { *; }
-keepclassmembers class com.example.data.model.** {
    public <init>(...);
    public <fields>;
}

# Domain models used in calculations and state
-keep class com.example.domain.** { *; }

# Keep Coroutines & Lifecycle ViewModel constructors
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# ML Kit Barcode Scanning (bundled offline model)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
