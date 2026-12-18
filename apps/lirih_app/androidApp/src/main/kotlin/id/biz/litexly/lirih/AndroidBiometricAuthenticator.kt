package id.biz.litexly.lirih

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import id.biz.litexly.lirih.app.platform.BiometricAuthenticator

/**
 * Android `BiometricPrompt` adapter restricted to `BIOMETRIC_STRONG` (ADR-0001).
 * Never falls back to device credential automatically; users tap "Use PIN" to enter
 * the Lirih vault PIN/passphrase.
 */
class AndroidBiometricAuthenticator(
    private val activity: FragmentActivity,
) : BiometricAuthenticator {
    override fun isAvailable(): Boolean =
        BiometricManager
            .from(activity)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    override fun authenticate(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        if (!isAvailable()) {
            onFailure("Strong biometric authentication is not available on this device.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt =
            BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence,
                    ) {
                        onFailure(errString.toString())
                    }

                    override fun onAuthenticationFailed() {
                        onFailure("Biometric not recognized. Try again or enter your PIN.")
                    }
                },
            )
        val promptInfo =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText("Use PIN")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
        prompt.authenticate(promptInfo)
    }
}
