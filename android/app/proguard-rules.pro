# PRASHNA Production R8 / ProGuard Rules (Release Minification & Shrinking)

# Preserve generic signatures, annotations, and metadata for Hilt, Coroutines, and Serialization
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, Exceptions, SourceFile, LineNumberTable

# Domain & DTO models used by Firestore / Kotlinx Serialization
-keepclassmembers class com.prashna.app.domain.model.** { *; }
-keepclassmembers class com.prashna.app.data.** {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Kotlinx Serialization
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.prashna.app.**$$serializer { *; }

# Firebase SDKs & Play Integrity App Check
-dontwarn com.google.firebase.**
-dontwarn com.google.android.play.core.**
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.messaging.** { *; }
-keep class com.google.firebase.functions.** { *; }

# Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Crashlytics-ready stack trace preservation (enable plugin once Firebase Crashlytics is linked)
-renamesourcefileattribute SourceFile

# Hilt generated entry points
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Suppress benign annotation warnings on AndroidX Compose release builds
-dontwarn kotlin.Metadata
-dontwarn org.jetbrains.annotations.**
