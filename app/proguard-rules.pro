# --- ROOM DATABASE ---
-keep class com.walletz.app.data.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.TypeConverter <methods>;
}
-dontwarn androidx.room.paging.**

# --- VIEWMODEL & LIFECYCLE ---
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# --- KOTLIN, COROUTINES & COMPOSE STATE ---
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-dontwarn kotlinx.coroutines.**

# --- HARDENING & OPTIMASI TAMBAHAN ---

# 1. Ratakan seluruh struktur folder package ke root (hilangkan hirarki com.walletz.app.*)
-repackageclasses ''
-allowaccessmodification

# 2. Hapus log debug & string pesan log dari build release
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

# 3. Hapus string nama parameter bawaan compiler Kotlin (checkNotNullParameter)
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
}