# Keep Kotlin & Coroutines metadata clean
-keepattributes *Annotation*
-dontwarn kotlinx.coroutines.**

# Keep domain models for reflection/debug safety if needed
-keep class com.airwave.wifianalyzer.domain.model.** { *; }
