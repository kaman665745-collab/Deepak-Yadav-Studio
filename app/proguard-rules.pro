# ProGuard / R8 release keep rules for Maya Video AI Studio

-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Preserve @Keep models & Firestore document deserialization classes
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.data.remote.** { *; }
-keep class com.example.data.model.** { *; }

# Preserve Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Preserve Media3 Transformer / ExoPlayer reflection hooks
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Preserve Firebase AI Logic & App Check
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
