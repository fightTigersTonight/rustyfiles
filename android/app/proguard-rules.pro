# Keep JNA and UniFFI generated bindings intact
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class uniffi.rf_android.** { *; }
