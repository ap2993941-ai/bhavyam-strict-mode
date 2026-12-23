# Keep Gson generic type signatures and reflection metadata
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Keep app data models serialized by Gson
-keep class com.disciplinedminds.focus.BreakWindow { *; }
-keep class com.disciplinedminds.focus.FocusSessionRecord { *; }
-keep class com.disciplinedminds.focus.FocusStatsSnapshot { *; }
-keep class com.disciplinedminds.alarm.FocusAlarm { *; }
-keep class com.disciplinedminds.alarm.BreakAlarmSettings { *; }
-keep enum com.disciplinedminds.alarm.VibrationPattern { *; }
-keep class com.disciplinedminds.ui.schedule.Schedule { *; }
-keep class com.disciplinedminds.youtube.WatchSession { *; }
-keep class com.disciplinedminds.youtube.DailyStats { *; }
-keep class com.disciplinedminds.youtube.ProductivityAnalysis { *; }
-keep enum com.disciplinedminds.youtube.ProductivityCategory { *; }
-keep enum com.disciplinedminds.youtube.Achievement { *; }
-keep class com.disciplinedminds.applist.AppInfo { *; }

# Keep enum values/valueOf
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}