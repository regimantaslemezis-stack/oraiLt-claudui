# Keep serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.orailt.pro.**$$serializer { *; }
-keepclassmembers class com.orailt.pro.** {
    *** Companion;
}
-keepclasseswithmembers class com.orailt.pro.** {
    kotlinx.serialization.KSerializer serializer(...);
}
