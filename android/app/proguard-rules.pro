# Keep Retrofit service method annotations and Kotlin serialization generated serializers.
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class **$$serializer { <fields>; }
