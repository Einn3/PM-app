# NodeWarden R8 / ProGuard rules

# Moshi reflection DTOs & Kotlin metadata
-keep class com.example.network.** { *; }
-keepclassmembers class com.example.network.** { *; }
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod
-keep @interface com.squareup.moshi.JsonClass
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# Room entities
-keep class com.example.data.local.** { *; }

# Retrofit / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# ZXing
-dontwarn com.google.zxing.**
