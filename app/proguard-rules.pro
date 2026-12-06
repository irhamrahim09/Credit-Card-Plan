# Preserve @JavascriptInterface bridge methods for R8 release minification
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface, *Annotation*

# Preserve native One UI AppWidgetProviders
-keep class com.example.FoldCreditLedgerWidgetProvider { *; }
-keep class com.example.FoldCreditGuardWidgetProvider { *; }
