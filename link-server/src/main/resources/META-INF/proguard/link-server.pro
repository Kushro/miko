# MIKO --> Link: R8 rules shipped inside the link-server jar (R8 reads META-INF/proguard/*.pro of
# every dependency), so app/proguard-rules.pro stays untouched.

# Ktor server (CIO + WebSockets + StatusPages). Optional JVM-only integrations are absent on Android.
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn java.lang.instrument.**
-dontwarn sun.misc.Signal
-dontwarn sun.misc.SignalHandler
-dontwarn reactor.blockhound.**

# atomicfu-generated field updaters look fields up by name.
-keepclassmembers class io.ktor.** {
    volatile <fields>;
}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# The engine factory and the plugins are referenced directly, but Ktor resolves a few defaults
# through ServiceLoader; keep the service implementations it ships.
-keep class io.ktor.server.cio.CIO { *; }
-keep class * implements io.ktor.server.engine.ApplicationEngineFactory { *; }
-keepnames class io.ktor.** implements kotlinx.coroutines.CoroutineExceptionHandler

# Wire DTOs (tachiyomi.link.api) and the paired-device record: kotlinx.serialization looks the
# generated serializers up by name, and the sealed LinkEvent needs its subclass serializers.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep,includedescriptorclasses class tachiyomi.link.**$$serializer { *; }
-keepclassmembers class tachiyomi.link.** {
    *** Companion;
}
-keepclasseswithmembers class tachiyomi.link.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class tachiyomi.link.api.** { *; }
-keep class tachiyomi.link.LinkPairedDevice { *; }
# MIKO <--
