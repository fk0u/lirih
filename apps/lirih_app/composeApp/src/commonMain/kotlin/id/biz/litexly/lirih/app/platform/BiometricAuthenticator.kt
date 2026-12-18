package id.biz.litexly.lirih.app.platform

/**
 * Injected biometric authentication prompt (ADR-0001).
 *
 * - Android: backed by `androidx.biometric.BiometricPrompt` (strong biometrics).
 * - Desktop / tests: returns unavailable / falls back to PIN/passphrase.
 */
interface BiometricAuthenticator {
    fun isAvailable(): Boolean

    fun authenticate(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    )
}

object UnavailableBiometricAuthenticator : BiometricAuthenticator {
    override fun isAvailable(): Boolean = false

    override fun authenticate(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        onFailure("Biometric authentication unavailable on this device")
    }
}
