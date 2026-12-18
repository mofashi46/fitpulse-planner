# Keep kotlinx.serialization generated serializers for release builds.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.fitpulse.planner.model.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
