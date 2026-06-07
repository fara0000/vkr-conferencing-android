## Kotlin / Coroutines
-keepattributes Signature, *Annotation*, InnerClasses

## kotlinx-serialization
-keep,includedescriptorclasses class com.vkr.conferencing.**$$serializer { *; }
-keepclassmembers class com.vkr.conferencing.** {
    *** Companion;
}
-keepclasseswithmembers class com.vkr.conferencing.** {
    kotlinx.serialization.KSerializer serializer(...);
}

## WebRTC native
-keep class org.webrtc.** { *; }
-keep interface org.webrtc.** { *; }

## Firebase
-keep class com.google.firebase.** { *; }

## Telecom (ConnectionService)
-keep class com.vkr.conferencing.platform.callui.** { *; }
