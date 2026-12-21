# Reglas R8 / ProGuard para lunaReader

# Mantener clases nativas JNI de libarchive
-keep class me.zhanghai.android.libarchive.** { *; }

# Mantener rutas de Navigation Compose con kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.lector.epubcomics.AppRoute** { *; }
-keepclassmembers class com.lector.epubcomics.AppRoute** {
    *** Companion;
}

# Readium Kotlin Toolkit
-keep class org.readium.** { *; }
-dontwarn org.readium.**

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
