# R8 rules for the release build (APP-REL-001).

# ONNX Runtime: native code (libonnxruntime4j_jni.so) creates and calls these classes
# through JNI by name, so R8 must not rename or remove them.
-keep class ai.onnxruntime.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class ai.onnxruntime.** {
    native <methods>;
}

# kotlinx.serialization: keep @Serializable classes and their generated serializers
# (model/model_meta.json is parsed into ModelMeta / Thresholds).
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep,includedescriptorclasses class org.agroleaf.app.**$$serializer { *; }
-keepclassmembers class org.agroleaf.app.** {
    *** Companion;
}
-keepclasseswithmembers class org.agroleaf.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class org.agroleaf.app.** { *; }

# Room: generated *_Impl classes are found by reflection from the database class name.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**
