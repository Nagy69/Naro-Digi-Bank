# R8 rules for the release build (conservative: keep what is read by reflection).

# Gson maps JSON <-> these classes by field name.
-keep class com.digibank.app.data.net.Models { *; }
-keep class com.digibank.app.data.net.Models$* { *; }
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod

# Retrofit service interface.
-keep interface com.digibank.app.data.net.CityApi { *; }

# JavaMail / Activation use reflection and service loading.
-keep class com.sun.mail.** { *; }
-keep class javax.mail.** { *; }
-keep class javax.activation.** { *; }
-keep class com.sun.activation.** { *; }
-dontwarn java.awt.**
-dontwarn javax.security.sasl.**
-dontwarn javax.naming.**
-dontwarn org.apache.harmony.**
-dontwarn com.sun.mail.**

# OkHttp optional platforms.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep readable stack traces for debugging crashes.
-keepattributes SourceFile, LineNumberTable
