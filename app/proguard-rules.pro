# release rules

# serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class it.cvto.diario.data.backup.**$$serializer { *; }
-keepclassmembers class it.cvto.diario.data.backup.** {
    *** Companion;
}
-keep,includedescriptorclasses class it.cvto.diario.data.gear.**$$serializer { *; }
-keepclassmembers class it.cvto.diario.data.gear.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}

# room
-keep class it.cvto.diario.data.db.** { *; }

# widgets and receivers
-keep class it.cvto.diario.widget.NextShiftWidgetProvider { *; }
-keep class it.cvto.diario.notifications.ShiftReminderReceiver { *; }

# mlkit ocr
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
