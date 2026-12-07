# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.phptrainer.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
