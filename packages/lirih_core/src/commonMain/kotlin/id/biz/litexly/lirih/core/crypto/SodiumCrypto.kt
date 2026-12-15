package id.biz.litexly.lirih.core.crypto

import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * Pure Kotlin abstraction over libsodium's high-level APIs (I-3, ADR-0009).
 *
 * Every implementation MUST delegate directly to official libsodium primitives.
 * No hand-rolled cryptography is permitted anywhere in `lirih_core`.
 */
public interface SodiumCrypto {
    // CSPRNG (I-1)
    public fun randomBytes(length: Int): ByteArray

    // AEAD: crypto_aead_xchacha20poly1305_ietf (I-3)
    public fun aeadEncrypt(
        key: ByteArray,
        nonce: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray,
    ): LirihResult<ByteArray>

    public fun aeadDecrypt(
        key: ByteArray,
        nonce: ByteArray,
        ciphertext: ByteArray,
        associatedData: ByteArray,
    ): LirihResult<ByteArray>

    // Secretstream: crypto_secretstream_xchacha20poly1305 (I-3)
    public fun secretStreamEncryptChunks(
        key: ByteArray,
        chunks: List<ByteArray>,
    ): LirihResult<SecretStreamEncrypted>

    public fun secretStreamDecryptChunks(
        key: ByteArray,
        header: ByteArray,
        encryptedChunks: List<ByteArray>,
    ): LirihResult<List<ByteArray>>

    // Ed25519 detached signatures (I-3)
    public fun ed25519KeypairFromSeed(seed32: ByteArray): LirihResult<Ed25519Keypair>

    public fun ed25519SignDetached(
        secretKey64: ByteArray,
        message: ByteArray,
    ): LirihResult<ByteArray>

    public fun ed25519VerifyDetached(
        publicKey32: ByteArray,
        message: ByteArray,
        signature64: ByteArray,
    ): Boolean

    // X25519 key exchange (I-3)
    public fun x25519PublicKeyFromSecret(secretKey32: ByteArray): LirihResult<ByteArray>

    public fun x25519ScalarMult(
        secretKey32: ByteArray,
        publicKey32: ByteArray,
    ): LirihResult<ByteArray>

    // Argon2id password hashing (I-3)
    public fun argon2idHash(
        password: ByteArray,
        salt16: ByteArray,
        opsLimit: Long,
        memLimitBytes: Long,
        outLength: Int = KEY_BYTES,
    ): LirihResult<ByteArray>

    // BLAKE2b generic hash (unkeyed & keyed KDF, I-3, ADR-0004)
    public fun blake2b(
        message: ByteArray,
        key: ByteArray? = null,
        outLength: Int = HASH_BYTES,
    ): LirihResult<ByteArray>

    // SHA-256 (used strictly for BIP39 mnemonic checksum validation)
    public fun sha256(message: ByteArray): ByteArray

    // Padding: sodium_pad / sodium_unpad (I-3, I-7)
    public fun pad(
        data: ByteArray,
        blockSize: Int = OP_PAD_BLOCK_SIZE,
    ): LirihResult<ByteArray>

    public fun unpad(
        padded: ByteArray,
        blockSize: Int = OP_PAD_BLOCK_SIZE,
    ): LirihResult<ByteArray>

    // Constant-time comparison & memory zeroing (I-3, I-5)
    public fun constantTimeEquals(
        a: ByteArray,
        b: ByteArray,
    ): Boolean

    public fun zeroMemory(buffer: ByteArray)

    public companion object {
        public const val KEY_BYTES: Int = 32
        public const val AEAD_NONCE_BYTES: Int = 24
        public const val AEAD_TAG_BYTES: Int = 16
        public const val SECRETSTREAM_HEADER_BYTES: Int = 24
        public const val SECRETSTREAM_ABYTES: Int = 17
        public const val ED25519_SEED_BYTES: Int = 32
        public const val ED25519_PUBLIC_KEY_BYTES: Int = 32
        public const val ED25519_SECRET_KEY_BYTES: Int = 64
        public const val ED25519_SIGNATURE_BYTES: Int = 64
        public const val X25519_KEY_BYTES: Int = 32
        public const val ARGON2_SALT_BYTES: Int = 16
        public const val HASH_BYTES: Int = 32
        public const val OP_PAD_BLOCK_SIZE: Int = 256
    }
}

public class Ed25519Keypair(
    public val publicKey: ByteArray,
    public val secretKey: ByteArray,
) {
    override fun toString(): String = "Ed25519Keypair(redacted)"
}

public class X25519Keypair(
    public val publicKey: ByteArray,
    public val secretKey: ByteArray,
) {
    override fun toString(): String = "X25519Keypair(redacted)"
}

public class SecretStreamEncrypted(
    public val header: ByteArray,
    public val chunks: List<ByteArray>,
)

/**
 * Source of randomness injected into protocol operations (I-1).
 *
 * Production code MUST always use [CsprngRandomSource]. Deterministic sources
 * exist only in tests and `tools/vectorgen`.
 */
public fun interface RandomSource {
    public fun nextBytes(length: Int): ByteArray
}

public class CsprngRandomSource(
    private val sodium: SodiumCrypto,
) : RandomSource {
    override fun nextBytes(length: Int): ByteArray = sodium.randomBytes(length)
}

/**
 * Canonical domain-separated KDF and Hash helpers per `spec/protocol.md` §3
 * and ADR-0004.
 */
public object DomainCrypto {
    public const val LABEL_LUK: String = "lirih/v1/luk"
    public const val LABEL_ITEM_KEY: String = "lirih/v1/item-key"
    public const val LABEL_OP_HASH: String = "lirih/v1/op-hash"
    public const val LABEL_DEVICE_LOG_HASH: String = "lirih/v1/device-log-hash"
    public const val LABEL_DEVICE_ACK: String = "lirih/v1/device-ack"
    public const val LABEL_DEVICE_NAME: String = "lirih/v1/device-name"
    public const val LABEL_EPOCH_WRAP: String = "lirih/v1/epoch-wrap"
    public const val LABEL_PAIRING_SESSION: String = "lirih/v1/pairing-session"
    public const val LABEL_PAIRING_SAS: String = "lirih/v1/pairing-sas"
    public const val LABEL_AUTH_CHALLENGE: String = "lirih/v1/auth-challenge"
    public const val LABEL_RECOVERY_ENC_KEY: String = "lirih/v1/recovery-enc-key"
    public const val LABEL_RECOVERY_SIGN_KEY: String = "lirih/v1/recovery-sign-key"
    public const val LABEL_RECOVERY_BLOB: String = "lirih/v1/recovery-blob"

    public fun domainInput(
        label: String,
        context: ByteArray,
    ): ByteArray {
        val labelBytes = label.encodeToByteArray()
        val out = ByteArray(labelBytes.size + 1 + context.size)
        labelBytes.copyInto(out, 0)
        out[labelBytes.size] = 0
        context.copyInto(out, labelBytes.size + 1)
        return out
    }

    public fun kdf(
        sodium: SodiumCrypto,
        key32: ByteArray,
        label: String,
        context: ByteArray,
    ): LirihResult<ByteArray> =
        sodium.blake2b(
            message = domainInput(label, context),
            key = key32,
            outLength = SodiumCrypto.KEY_BYTES,
        )

    public fun hash(
        sodium: SodiumCrypto,
        label: String,
        data: ByteArray,
    ): LirihResult<ByteArray> =
        sodium.blake2b(
            message = domainInput(label, data),
            key = null,
            outLength = SodiumCrypto.HASH_BYTES,
        )

    public fun deriveLuk(
        sodium: SodiumCrypto,
        dwkSecret32: ByteArray,
        pinKey32: ByteArray,
    ): LirihResult<ByteArray> = kdf(sodium, dwkSecret32, LABEL_LUK, pinKey32)
}
