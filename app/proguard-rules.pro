# Keep Kotlinx Serialization generated serializers & companion serializer() methods
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.bioengine.core.model.**$$serializer { *; }
-keepclassmembers class com.bioengine.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.bioengine.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Android manifest-registered components
-keep class com.bioengine.app.BioEngineApplication { *; }
-keep class com.bioengine.app.MainActivity { *; }
-keep class com.bioengine.app.adapters.BioEngineNotificationReceiver { *; }
-keep class com.bioengine.app.adapters.BioEngineBootReceiver { *; }
-keep class com.bioengine.app.adapters.BioEngineBackgroundJobService { *; }
