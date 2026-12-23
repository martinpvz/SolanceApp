# ===================================================
# PROGUARD RULES - SOLANCEAPP
# ===================================================
# Reglas de ofuscación y optimización para builds de release
# Mantiene información necesaria para debugging sin exponer código

# Preservar información de líneas para stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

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
# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# ===================================================
# GSON (Para JSON serialization)
# ===================================================
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
# Compose, Gson, Hilt y Biometric ya traen sus propias reglas dentro de cada biblioteca.
# Lo propio sí hay que conservarlo: los respaldos se leen y escriben por el nombre de cada campo.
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
# NOTIFICATION LISTENER SERVICE
# ===================================================
# Mantener el servicio de detección de notificaciones bancarias
-keep class com.example.solanceapp.service.BankNotificationListener { *; }

# Mantener clases necesarias para NotificationListenerService
-keep class * extends android.service.notification.NotificationListenerService {
    public <methods>;
    public <init>(...);
}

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
