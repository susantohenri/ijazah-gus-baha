# Add project specific ProGuard rules here.
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
