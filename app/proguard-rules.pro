# Preserve Kotlin metadata & annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

# MindPulse entrypoints & Android components
-keep class com.mindpulse.app.MindPulseApplication { *; }
-keep class com.mindpulse.app.MainActivity { *; }
-keep class com.mindpulse.app.service.ScrollMonitorService { *; }
-keep class com.mindpulse.app.service.BlockOverlayActivity { *; }
-keep class com.mindpulse.app.widget.** { *; }

# Hilt & Dagger EntryPoints
-keep @dagger.hilt.EntryPoint interface * { *; }
-keep @dagger.hilt.internal.GeneratedEntryPoint interface * { *; }
-keepclassmembers class * {
    @dagger.hilt.android.AndroidEntryPoint *;
}

# Room Database & Entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.**

# Jetpack Glance AppWidgets & ActionCallbacks
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }

# DataStore & Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.flow.**
