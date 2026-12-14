-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keep class androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }

-keep class io.github.solarappshowcase.app.data.local.CachedDataPoint { *; }
-keep class io.github.solarappshowcase.app.data.local.CachedDashboard { *; }
-keep class io.github.solarappshowcase.app.data.local.CachedHistory { *; }
-keep class io.github.solarappshowcase.app.domain.model.** { *; }
-keep class **$$serializer { *; }
-keepclassmembers class **$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
