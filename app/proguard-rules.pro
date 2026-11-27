# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep Kotlin serialization metadata and generated serializers.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.devstdio.animeviewer.**$$serializer { *; }
-keepclassmembers class com.devstdio.animeviewer.** {
    *** Companion;
}
-keepclasseswithmembers class com.devstdio.animeviewer.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.devstdio.animeviewer.data.model.** { *; }

# Jsoup uses a few implementation details; keep warnings quiet.
-dontwarn org.jsoup.**
-dontwarn org.jspecify.**

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
