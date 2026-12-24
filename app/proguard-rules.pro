# Kotlinx Serialization (only backup models & MetricType need serializers)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.myworkout.app.domain.backup.**$$serializer { *; }
-keepclassmembers class com.myworkout.app.domain.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.myworkout.app.domain.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.myworkout.app.data.local.entity.MetricType$$serializer { *; }
-keepclassmembers class com.myworkout.app.data.local.entity.MetricType {
    *** Companion;
}
-keepclasseswithmembers class com.myworkout.app.data.local.entity.MetricType {
    kotlinx.serialization.KSerializer serializer(...);
}
