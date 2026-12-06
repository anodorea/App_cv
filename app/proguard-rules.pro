# R8 / ProGuard rules per Diario CV Torino (release minification + resource shrinking)

# kotlinx.serialization (BackupPayload e GearTrackerState)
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

# Room entities / DAOs
-keep class it.cvto.diario.data.db.** { *; }

# Android AppWidget & BroadcastReceiver / Notification entry points
-keep class it.cvto.diario.widget.NextShiftWidgetProvider { *; }
-keep class it.cvto.diario.notifications.ShiftReminderReceiver { *; }

# ML Kit bundled Text Recognition
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
