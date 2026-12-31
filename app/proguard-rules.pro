# Keep Firestore data models and reflection annotations for R8 release shrinking.
-keep class com.example.data.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Preserve Kotlin coroutines & Firebase Auth/Firestore reflection hooks.
-dontwarn kotlin.reflect.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
