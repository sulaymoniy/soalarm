# R8 rules for the release build (minify + resource shrinking are on).
# Most libraries ship their own consumer rules; these cover what they don't, plus readable
# crash reports.

# --- Readable Crashlytics stack traces (the mapping file is uploaded by the Crashlytics plugin) ---
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile
-keep public class * extends java.lang.Exception

# --- MediaPipe: native code + protobuf reflection ---
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
# MediaPipe logs through Flogger, which finds its calling class by name on the stack. Renamed,
# it throws "no caller found" and the hand tracker can't start (release builds only).
-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**
# MediaPipe's optional parts that aren't on Android.
-dontwarn javax.annotation.processing.**
-dontwarn javax.lang.model.**
-dontwarn com.google.auto.value.**

# --- ML Kit (barcode, pose, labeling): models are loaded by native code ---
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.mlkit.**

# --- Room: generated database implementations are created by name ---
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# --- Firebase / Google sign-in (Credential Manager) ---
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# --- osmdroid (run maps) ---
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# --- Glance widgets: receivers are in the manifest; action callbacks are created by name ---
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(); }

# --- WorkManager: workers are created by class name ---
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# --- No verbose, debug or info logs in release ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# --- Our own enums are stored by name (prefs, database, backups) ---
-keepclassmembers enum com.sulaymoniy.soalarm.** { *; }
