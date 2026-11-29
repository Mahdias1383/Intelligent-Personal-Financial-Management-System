# Tarazino R8 / ProGuard optimization rules

# Preserve enum values() and valueOf(String) used for persistence serialization
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve WorkManager workers instantiated via reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve Room entities and generated database implementations
-keep class com.example.data.TarazinoDatabase_Impl { *; }
-keep @androidx.room.Entity class com.example.data.** { *; }

# Keep Firebase App Check dynamic resource lookup target
-keep class com.example.ai.AppCheckInitializerKt { *; }
