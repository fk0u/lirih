package id.biz.litexly.lirih.app.platform

import id.biz.litexly.lirih.core.codec.hexToBytes
import id.biz.litexly.lirih.core.codec.toHexString
import id.biz.litexly.lirih.core.errors.LirihResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Production Desktop JVM implementation of [VaultPlatformCrypto]:
 * - `SecureRandom` CSPRNG (I-1)
 * - PBKDF2-HMAC-SHA256 (210,000 iterations, 16-byte salt, constant-time compare)
 * - Real BIP39 24-word mnemonic encoding via SHA-256 checksum
 * - Real Ktor OkHttp `/healthz` reachability probe
 */
object DesktopVaultPlatformCrypto : VaultPlatformCrypto {
    private const val PBKDF2_ITERATIONS: Int = 210_000
    private const val PBKDF2_KEY_BITS: Int = 256
    private const val SALT_BYTES: Int = 16

    private val csprng = SecureRandom()
    private val httpClient: HttpClient by lazy { HttpClient(OkHttp) }

    override fun hashPin(pin: String): Pair<String, String> {
        val salt = ByteArray(SALT_BYTES).also { csprng.nextBytes(it) }
        val hash = pbkdf2(pin, salt)
        return salt.toHexString() to hash.toHexString()
    }

    override fun verifyPin(
        pin: String,
        saltHex: String,
        expectedHashHex: String,
    ): Boolean {
        val salt = (saltHex.hexToBytes() as? LirihResult.Ok)?.value ?: return false
        val expected = (expectedHashHex.hexToBytes() as? LirihResult.Ok)?.value ?: return false
        val actual = pbkdf2(pin, salt)
        return MessageDigest.isEqual(actual, expected)
    }

    override fun generateRecoveryEntropyHex(): String = ByteArray(32).also { csprng.nextBytes(it) }.toHexString()

    override fun entropyHexToMnemonic(entropyHex: String): List<String> =
        encodeBip39Mnemonic(entropyHex) { bytes -> MessageDigest.getInstance("SHA-256").digest(bytes) }

    override fun generatePairingSessionPayload(serverUrl: String): String {
        val session = ByteArray(16).also { csprng.nextBytes(it) }.toHexString()
        val ephPk = ByteArray(32).also { csprng.nextBytes(it) }.toHexString()
        val srv = serverUrl.trim()
        return if (srv.isNotEmpty()) "lirih-v1:s=$session:pk=$ephPk:u=$srv" else "lirih-v1:s=$session:pk=$ephPk"
    }

    override fun derivePairingSas(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("lirih/v1/sas\u0000$payload".encodeToByteArray())
        val raw =
            ((digest[0].toInt() and 0x7F) shl 24) or
                ((digest[1].toInt() and 0xFF) shl 16) or
                ((digest[2].toInt() and 0xFF) shl 8) or
                (digest[3].toInt() and 0xFF)
        val digits = (raw % 1_000_000).toString().padStart(6, '0')
        return "${digits.substring(0, 3)} ${digits.substring(3, 6)}"
    }

    override suspend fun checkServerHealth(serverUrl: String): Boolean {
        val trimmed = serverUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return false
        return withContext(Dispatchers.IO) {
            try {
                httpClient.get("$trimmed/healthz").status.isSuccess()
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun pbkdf2(
        pin: String,
        salt: ByteArray,
    ): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            chars.fill('\u0000')
            spec.clearPassword()
        }
    }
}
