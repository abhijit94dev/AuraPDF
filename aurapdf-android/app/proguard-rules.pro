# Keep UniFFI / JNA bindings intact under R8
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class uniffi.aurapdf_core.** { *; }
-dontwarn com.sun.jna.**
