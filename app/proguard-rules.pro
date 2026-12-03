# R8 keep rules for JaquiSMS release builds.

-keepattributes Signature, InnerClasses, EnclosingMethod, AnnotationDefault
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Retrofit
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# kotlinx.serialization generated serializers and companions
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jaquisoft.jaquisms.**$$serializer { *; }
-keepclassmembers class com.jaquisoft.jaquisms.** {
    *** Companion;
}
-keepclasseswithmembers class com.jaquisoft.jaquisms.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontnote kotlinx.serialization.**

# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# Hilt / Dagger generated code is covered by consumer rules.
-dontwarn dagger.hilt.**

# Keep enum values used through reflection by serializers.
-keepclassmembers enum com.jaquisoft.jaquisms.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}