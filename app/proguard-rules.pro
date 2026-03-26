# Androllama ProGuard rules

# Keep Hilt generated code
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }

# Keep Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.dickshmiggletm.androllama.**$$serializer { *; }
-keepclassmembers class com.dickshmiggletm.androllama.** {
    *** Companion;
}
-keepclasseswithmembers class com.dickshmiggletm.androllama.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities
-keep class com.dickshmiggletm.androllama.data.db.entities.** { *; }
-keep class com.dickshmiggletm.androllama.data.db.dao.** { *; }

# Keep Retrofit / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class retrofit2.** { *; }
-keepattributes Signature
-keepattributes Exceptions

# Keep Gson model classes
-keep class com.dickshmiggletm.androllama.data.api.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }

# PDFBox
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn org.apache.**

# Jsoup
-keep class org.jsoup.** { *; }

# General Android
-keepattributes SourceFile,LineNumberTable
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
