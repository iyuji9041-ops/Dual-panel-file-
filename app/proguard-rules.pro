# Keep line numbers and sanitize source file name in release stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Shizuku user service + AIDL stubs are instantiated by name in another process.
-keep class com.zaswix.dualfiles.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }
