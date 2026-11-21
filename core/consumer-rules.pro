# Core Proguard rules
-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.* *;
}
