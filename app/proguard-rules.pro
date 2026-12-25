# Keep AndroidX WebKit ProfileStore reflection targets
-keep class androidx.webkit.** { *; }
-keep interface androidx.webkit.** { *; }

# Keep Coil image loader classes
-keep class coil.** { *; }
-dontwarn okhttp3.**

# Keep WebView JavaScript interfaces if added later
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
