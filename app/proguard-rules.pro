# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keepclassmembers @kotlinx.serialization.Serializable class com.portativ.app.** { *** Companion; *** INSTANCE; kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.portativ.app.**$$serializer { *; }
# Retrofit 3 + Kotlin
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn org.slf4j.**
