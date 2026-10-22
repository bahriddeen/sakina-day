# kotlinx.serialization, Room and Hilt ship their own consumer rules.

# WorkManager (used by the Glance home-screen widget) creates these by reflection; R8 full mode
# otherwise strips their no-argument constructors and the widget never loads.
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# Glance instantiates widget click actions by reflection.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Glance tells widget kinds apart by their GlanceAppWidget class name (GlanceAppWidgetManager.getGlanceIds).
# R8 otherwise merges TodayWidget, PrayerWidget and FocusWidget into one class, so updating one kind redrew
# every placed widget with that kind's content (the Pomodoro widget showed Today's tasks).
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(); }
