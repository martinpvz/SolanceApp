# ===================================================
# PROGUARD RULES - SOLANCEAPP
# ===================================================
# Reglas de ofuscación y optimización para builds de release
# Mantiene información necesaria para debugging sin exponer código

# Preservar información de líneas para stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ===================================================
# JETPACK COMPOSE
# ===================================================
-keep class androidx.compose.** { *; }
-keep @androidx.compose.runtime.Composable class * { *; }
-keep @androidx.compose.runtime.Stable class * { *; }

# ===================================================
# ROOM DATABASE
# ===================================================
# Mantener entidades de Room
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Mantener TypeConverters de Room
-keep class com.example.solanceapp.data.model.Converters { *; }

# SQLCipher usa JNI; conservar sus descriptores nativos en builds minificados.
-keep,includedescriptorclasses class net.zetetic.database.** { *; }
-keep,includedescriptorclasses interface net.zetetic.database.** { *; }

# ===================================================
# KOTLIN & COROUTINES
# ===================================================
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt

-keep,includedescriptorclasses class com.example.solanceapp.**$$serializer { *; }
-keepclassmembers class com.example.solanceapp.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.solanceapp.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# ===================================================
# GSON (Para JSON serialization)
# ===================================================
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Mantener modelos de datos para serialización
-keep class com.example.solanceapp.data.model.** { *; }
-keep class com.example.solanceapp.data.export.** { *; }

# ===================================================
# VIEWMODELS & NAVIGATION
# ===================================================
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# ===================================================
# PARCELIZE
# ===================================================
-keep class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ===================================================
# BIOMETRIC
# ===================================================
-keep class androidx.biometric.** { *; }

# ===================================================
# HILT
# ===================================================
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }

# ===================================================
# NOTIFICATION LISTENER SERVICE
# ===================================================
# Mantener el servicio de detección de notificaciones bancarias
-keep class com.example.solanceapp.service.BankNotificationListener { *; }
-keep class com.example.solanceapp.service.TransactionReceiverActivity { *; }
-keep class com.example.solanceapp.service.NotificationDismissReceiver { *; }

# Mantener clases necesarias para NotificationListenerService
-keep class * extends android.service.notification.NotificationListenerService {
    public <methods>;
    public <init>(...);
}

# Mantener DetectedTransaction (Parcelable)
-keep class com.example.solanceapp.data.model.DetectedTransaction { *; }

# ===================================================
# REFLECTION & NATIVE METHODS
# ===================================================
-keepclassmembers class * {
    native <methods>;
}

# ===================================================
# OPTIMIZACIÓN
# ===================================================
# Eliminar logs en producción
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}

# ===================================================
# WARNINGS A IGNORAR
# ===================================================
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
