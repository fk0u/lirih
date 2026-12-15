package id.biz.litexly.lirih.app.platform

/**
 * Hardware-backed keystore abstraction (I-4, ADR-0001).
 *
 * - Android: StrongBox (fallback TEE) AES-256-GCM Device Wrapping Key +
 *   second biometric-gated key (`setUserAuthenticationParameters`).
 * - Desktop (Phase 5): DPAPI (Windows), libsecret (Linux), Keychain (macOS).
 */
interface HardwareKeystore {
    fun isStrongBoxBacked(): Boolean

    fun currentBootCount(): Int

    fun wrapWithDeviceKey(plaintext: ByteArray): ByteArray

    fun unwrapWithDeviceKey(ciphertext: ByteArray): ByteArray

    fun wrapWithBiometricKey(plaintext: ByteArray): ByteArray

    fun unwrapWithBiometricKey(ciphertext: ByteArray): ByteArray

    fun invalidateBiometricKey()
}

/** Sensitive clipboard copy with OS auto-clear & `EXTRA_IS_SENSITIVE` (I-17). */
interface SensitiveClipboard {
    fun copySensitive(
        text: String,
        autoClearEnabled: Boolean,
    )
}

/** Screen capture protection (`FLAG_SECURE` on Android, default ON, I-17). */
interface ScreenProtectionController {
    fun setScreenshotProtectionEnabled(enabled: Boolean)
}

/** Client-side EXIF metadata stripper for photo attachments (I-16). */
interface ExifStripper {
    fun stripExif(imageBytes: ByteArray): ByteArray
}

/** Default no-op implementation for headless tests and non-Android previews. */
object NoOpPlatformSecurity : SensitiveClipboard, ScreenProtectionController, ExifStripper {
    override fun copySensitive(
        text: String,
        autoClearEnabled: Boolean,
    ) = Unit

    override fun setScreenshotProtectionEnabled(enabled: Boolean) = Unit

    override fun stripExif(imageBytes: ByteArray): ByteArray = imageBytes
}
