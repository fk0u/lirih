package id.biz.litexly.lirih

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import id.biz.litexly.lirih.app.platform.HardwareKeystore
import java.security.InvalidAlgorithmParameterException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Native Android Keystore implementation (I-4, ADR-0001).
 *
 * - Primary DWK: non-exportable AES-256-GCM in StrongBox (fallback TEE),
 *   unlocked-device-required.
 * - Secondary biometric key: gated by `AUTH_BIOMETRIC_STRONG` per-use,
 *   invalidated on reboot, 72 h, or 5 failures by `AppLockStateMachine`.
 */
class AndroidHardwareKeystore(
    private val context: Context,
) : HardwareKeystore {
    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    private var strongBoxBacked: Boolean = false

    override fun isStrongBoxBacked(): Boolean = strongBoxBacked

    override fun currentBootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    override fun wrapWithDeviceKey(plaintext: ByteArray): ByteArray =
        aesGcmEncrypt(getOrCreateKey(DWK_ALIAS, biometricPerUse = false), plaintext)

    override fun unwrapWithDeviceKey(ciphertext: ByteArray): ByteArray =
        aesGcmDecrypt(getOrCreateKey(DWK_ALIAS, biometricPerUse = false), ciphertext)

    override fun wrapWithBiometricKey(plaintext: ByteArray): ByteArray =
        aesGcmEncrypt(getOrCreateKey(BIOMETRIC_ALIAS, biometricPerUse = true), plaintext)

    override fun unwrapWithBiometricKey(ciphertext: ByteArray): ByteArray =
        aesGcmDecrypt(getOrCreateKey(BIOMETRIC_ALIAS, biometricPerUse = true), ciphertext)

    override fun invalidateBiometricKey() {
        if (keyStore.containsAlias(BIOMETRIC_ALIAS)) {
            keyStore.deleteEntry(BIOMETRIC_ALIAS)
        }
    }

    private fun isDeviceSecure(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isDeviceSecure == true
    }

    private fun getOrCreateKey(
        alias: String,
        biometricPerUse: Boolean,
    ): SecretKey {
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        return generateKey(
            alias = alias,
            biometricPerUse = biometricPerUse,
            tryStrongBox = true,
            tryUnlockedRequired = isDeviceSecure(),
        )
    }

    private fun generateKey(
        alias: String,
        biometricPerUse: Boolean,
        tryStrongBox: Boolean,
        tryUnlockedRequired: Boolean,
    ): SecretKey {
        val builder =
            KeyGenParameterSpec
                .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUnlockedDeviceRequired(tryUnlockedRequired)

        if (biometricPerUse && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // ADR-0001: require strong biometric auth per use
            builder.setUserAuthenticationRequired(true)
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        if (tryStrongBox) {
            builder.setIsStrongBoxBacked(true)
        }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        return try {
            keyGen.init(builder.build())
            val key = keyGen.generateKey()
            if (tryStrongBox) strongBoxBacked = true
            key
        } catch (e: ProviderException) {
            // Includes StrongBoxUnavailableException (subclass of ProviderException) and OEM KeyMint HAL errors
            when {
                tryStrongBox -> {
                    strongBoxBacked = false
                    generateKey(alias, biometricPerUse, tryStrongBox = false, tryUnlockedRequired = tryUnlockedRequired)
                }

                tryUnlockedRequired -> {
                    generateKey(alias, biometricPerUse, tryStrongBox = false, tryUnlockedRequired = false)
                }

                else -> {
                    throw e
                }
            }
        } catch (e: InvalidAlgorithmParameterException) {
            when {
                tryStrongBox -> {
                    strongBoxBacked = false
                    generateKey(alias, biometricPerUse, tryStrongBox = false, tryUnlockedRequired = tryUnlockedRequired)
                }

                tryUnlockedRequired -> {
                    generateKey(alias, biometricPerUse, tryStrongBox = false, tryUnlockedRequired = false)
                }

                else -> {
                    throw e
                }
            }
        }
    }

    private fun aesGcmEncrypt(
        key: SecretKey,
        plaintext: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ct = cipher.doFinal(plaintext)
        return iv + ct
    }

    private fun aesGcmDecrypt(
        key: SecretKey,
        ciphertext: ByteArray,
    ): ByteArray {
        require(ciphertext.size > GCM_IV_BYTES) { "Invalid keystore ciphertext" }
        val iv = ciphertext.copyOfRange(0, GCM_IV_BYTES)
        val ct = ciphertext.copyOfRange(GCM_IV_BYTES, ciphertext.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ct)
    }

    private companion object {
        const val ANDROID_KEYSTORE: String = "AndroidKeyStore"
        const val DWK_ALIAS: String = "id.biz.litexly.lirih.dwk.v1"
        const val BIOMETRIC_ALIAS: String = "id.biz.litexly.lirih.bio.v1"
        const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES: Int = 12
        const val GCM_TAG_BITS: Int = 128
    }
}
