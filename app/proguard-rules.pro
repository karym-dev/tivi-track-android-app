# Kotlinx Serialization: conservar Companion y $serializer para DTOs de TMDb, caché local y .tvtbackup
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keep,includedescriptorclasses class com.tivitrack.app.**$$serializer { *; }
-keepclassmembers class com.tivitrack.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.tivitrack.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
