package com.example.solanceapp.biometric

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class BiometricAuthManager(private val context: Context) {

    fun canAuthenticate(): BiometricAvailability {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(ALLOWED)) {
            BiometricManager.BIOMETRIC_SUCCESS ->
                BiometricAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                BiometricAvailability.NoHardware
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                BiometricAvailability.HardwareUnavailable
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                BiometricAvailability.NoneEnrolled
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                BiometricAvailability.SecurityUpdateRequired
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED ->
                BiometricAvailability.Unsupported
            BiometricManager.BIOMETRIC_STATUS_UNKNOWN ->
                BiometricAvailability.Unknown
            else -> BiometricAvailability.Unknown
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Autenticación biométrica",
        subtitle: String = "Verifica tu identidad",
        onSuccess: () -> Unit,
        onError: (errorCode: Int, errorMessage: String) -> Unit,
        onFailed: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(context)
        
        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errorCode, errString.toString())
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailed()
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private companion object {
        /**
         * Huella, rostro o el bloqueo del teléfono (PIN, patrón o contraseña). Sin el segundo camino,
         * quien borra sus huellas o agota los intentos se queda fuera de sus propios datos.
         * WEAK ya incluye a STRONG, y es la única combinación con PIN que admite Android 9 y 10.
         */
        const val ALLOWED = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    }
}

sealed class BiometricAvailability {
    object Available : BiometricAvailability()
    object NoHardware : BiometricAvailability()
    object HardwareUnavailable : BiometricAvailability()
    object NoneEnrolled : BiometricAvailability()
    object SecurityUpdateRequired : BiometricAvailability()
    object Unsupported : BiometricAvailability()
    object Unknown : BiometricAvailability()
}

fun BiometricAvailability.getUserMessage(): String {
    return when (this) {
        is BiometricAvailability.Available -> "Biometría disponible"
        is BiometricAvailability.NoHardware -> "Este dispositivo no tiene sensor biométrico"
        is BiometricAvailability.HardwareUnavailable -> "El sensor biométrico no está disponible"
        is BiometricAvailability.NoneEnrolled -> "Primero pon una huella, un rostro o un PIN en los ajustes de tu teléfono"
        is BiometricAvailability.SecurityUpdateRequired -> "Se requiere una actualización de seguridad"
        is BiometricAvailability.Unsupported -> "La autenticación biométrica no es compatible"
        is BiometricAvailability.Unknown -> "Estado de biometría desconocido"
    }
}
