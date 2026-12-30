# Keep domain models & OkHttp/JSON reflection safe under R8
-keep class com.groovedeck.app.model.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
