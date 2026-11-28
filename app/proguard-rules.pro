# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers for production crash diagnostics while hiding source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database, Entities, DAOs, and TypeConverters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <methods>;
}
-keep class com.example.data.local.converter.FinanceTypeConverters { *; }
-keepclassmembers enum com.example.domain.model.TransactionType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve FileProvider and AndroidX startup/lifecycle reflection targets
-keep class androidx.core.content.FileProvider { *; }
-keepclassmembers class * implements androidx.lifecycle.ViewModel {
    <init>(...);
}
