# Room
-keep class androidx.room.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.lirecord.note.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.lirecord.note.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.lirecord.note.data.backup.**$$serializer { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
