package id.biz.litexly.lirih.app.platform

import id.biz.litexly.lirih.core.codec.hexToBytes
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol

/**
 * Platform-backed crypto & network helpers for the Compose app layer:
 * - Salted PBKDF2-HMAC-SHA256 PIN hashing & constant-time verification
 * - CSPRNG 256-bit Recovery Key generation & BIP39 24-word encoding
 * - CSPRNG ephemeral pairing session payload & deterministic 6-digit SAS
 * - Server `/healthz` reachability probe
 */
interface VaultPlatformCrypto {
    fun hashPin(pin: String): Pair<String, String>

    fun verifyPin(
        pin: String,
        saltHex: String,
        expectedHashHex: String,
    ): Boolean

    fun generateRecoveryEntropyHex(): String

    fun entropyHexToMnemonic(entropyHex: String): List<String>

    fun generatePairingSessionPayload(serverUrl: String): String

    fun derivePairingSas(payload: String): String

    suspend fun checkServerHealth(serverUrl: String): Boolean
}

/**
 * Pure-Kotlin BIP39 24-word encoder delegating to [RecoveryProtocol.entropyToMnemonicWithSha256]
 * so mnemonic encoding never drifts from the verified BIP39 English wordlist.
 */
internal fun encodeBip39Mnemonic(
    entropyHex: String,
    sha256: (ByteArray) -> ByteArray,
): List<String> {
    val entropy = (entropyHex.hexToBytes() as? LirihResult.Ok)?.value ?: return emptyList()
    return (RecoveryProtocol.entropyToMnemonicWithSha256(entropy, sha256) as? LirihResult.Ok)?.value.orEmpty()
}

/** Deterministic test/preview fallback (never used in production Android/Desktop entrypoints). */
object TestFallbackVaultCrypto : VaultPlatformCrypto {
    override fun hashPin(pin: String): Pair<String, String> = "00" to "hash:${pin.length}:${pin.hashCode()}"

    override fun verifyPin(
        pin: String,
        saltHex: String,
        expectedHashHex: String,
    ): Boolean = expectedHashHex == "hash:${pin.length}:${pin.hashCode()}"

    override fun generateRecoveryEntropyHex(): String = "00".repeat(32)

    override fun entropyHexToMnemonic(entropyHex: String): List<String> =
        if (entropyHex.length == 64) {
            encodeBip39Mnemonic(entropyHex) { ByteArray(32) }
        } else {
            emptyList()
        }

    override fun generatePairingSessionPayload(serverUrl: String): String =
        "lirih-v1:s=0000000000000000:pk=0000000000000000:u=${serverUrl.trim()}"

    override fun derivePairingSas(payload: String): String {
        val code = (payload.hashCode() and 0x7FFFFFFF) % 1_000_000
        val padded = code.toString().padStart(6, '0')
        return "${padded.substring(0, 3)} ${padded.substring(3, 6)}"
    }

    override suspend fun checkServerHealth(serverUrl: String): Boolean = false
}
