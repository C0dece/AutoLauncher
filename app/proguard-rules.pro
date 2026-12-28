# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.autolauncher.**$$serializer { *; }
-keepclassmembers class com.autolauncher.** {
    *** Companion;
}

# usb-serial-for-android (only present in full flavor)
-keep class com.hoho.android.usbserial.** { *; }
