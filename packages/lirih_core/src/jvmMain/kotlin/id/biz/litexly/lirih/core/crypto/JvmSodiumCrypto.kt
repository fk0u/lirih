package id.biz.litexly.lirih.core.crypto

import com.goterl.lazysodium.LazySodiumJava
import com.goterl.lazysodium.SodiumJava
import com.goterl.lazysodium.interfaces.AEAD
import com.goterl.lazysodium.interfaces.PwHash
import com.goterl.lazysodium.interfaces.SecretStream
import com.sun.jna.Memory
import com.sun.jna.NativeLong
import com.sun.jna.ptr.IntByReference
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * JVM implementation of [SodiumCrypto] delegating directly to C `libsodium`
 * via `lazysodium-java` (I-3, ADR-0009).
 */
public class JvmSodiumCrypto : SodiumCrypto {
    private val lazySodium: LazySodiumJava = LazySodiumJava(SodiumJava())
    private val raw: SodiumJava = lazySodium.sodium

    override fun randomBytes(length: Int): ByteArray {
        require(length >= 0) { "length must be non-negative" }
        val out = ByteArray(length)
        if (length > 0) {
            raw.randombytes_buf(out, length)
        }
        return out
    }

    override fun aeadEncrypt(
        key: ByteArray,
        nonce: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray,
    ): LirihResult<ByteArray> {
        if (key.size != SodiumCrypto.KEY_BYTES || nonce.size != SodiumCrypto.AEAD_NONCE_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Invalid AEAD key or nonce length"))
        }
        val ct = ByteArray(plaintext.size + SodiumCrypto.AEAD_TAG_BYTES)
        val ctLen = longArrayOf(0L)
        val ok =
            raw.crypto_aead_xchacha20poly1305_ietf_encrypt(
                ct,
                ctLen,
                plaintext,
                plaintext.size.toLong(),
                associatedData,
                associatedData.size.toLong(),
                null,
                nonce,
                key,
            ) == 0
        if (!ok) {
            return LirihResult.Err(LirihError.TamperDetected("AEAD encryption failed"))
        }
        return LirihResult.Ok(ct.copyOf(ctLen[0].toInt()))
    }

    override fun aeadDecrypt(
        key: ByteArray,
        nonce: ByteArray,
        ciphertext: ByteArray,
        associatedData: ByteArray,
    ): LirihResult<ByteArray> {
        if (key.size != SodiumCrypto.KEY_BYTES || nonce.size != SodiumCrypto.AEAD_NONCE_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Invalid AEAD key or nonce length"))
        }
        if (ciphertext.size < SodiumCrypto.AEAD_TAG_BYTES) {
            return LirihResult.Err(LirihError.TamperDetected("Ciphertext shorter than AEAD tag"))
        }
        val pt = ByteArray(ciphertext.size - SodiumCrypto.AEAD_TAG_BYTES)
        val ptLen = longArrayOf(0L)
        val ok =
            raw.crypto_aead_xchacha20poly1305_ietf_decrypt(
                pt,
                ptLen,
                null,
                ciphertext,
                ciphertext.size.toLong(),
                associatedData,
                associatedData.size.toLong(),
                nonce,
                key,
            ) == 0
        if (!ok) {
            zeroMemory(pt)
            return LirihResult.Err(LirihError.TamperDetected("AEAD authentication failed"))
        }
        return LirihResult.Ok(pt.copyOf(ptLen[0].toInt()))
    }

    override fun secretStreamEncryptChunks(
        key: ByteArray,
        chunks: List<ByteArray>,
    ): LirihResult<SecretStreamEncrypted> {
        if (key.size != SodiumCrypto.KEY_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Invalid secretstream key length"))
        }
        if (chunks.isEmpty()) {
            return LirihResult.Err(LirihError.InvalidEncoding("Secretstream requires >= 1 chunk"))
        }
        val state = SecretStream.State()
        val header = ByteArray(SodiumCrypto.SECRETSTREAM_HEADER_BYTES)
        if (raw.crypto_secretstream_xchacha20poly1305_init_push(state, header, key) != 0) {
            return LirihResult.Err(LirihError.TamperDetected("secretstream init_push failed"))
        }
        val encrypted = ArrayList<ByteArray>(chunks.size)
        for (i in chunks.indices) {
            val chunk = chunks[i]
            val tag =
                if (i == chunks.lastIndex) {
                    SecretStream.TAG_FINAL
                } else {
                    SecretStream.TAG_MESSAGE
                }
            val out = ByteArray(chunk.size + SodiumCrypto.SECRETSTREAM_ABYTES)
            val outLen = longArrayOf(0L)
            val rc =
                raw.crypto_secretstream_xchacha20poly1305_push(
                    state,
                    out,
                    outLen,
                    chunk,
                    chunk.size.toLong(),
                    null,
                    0L,
                    tag,
                )
            if (rc != 0) {
                return LirihResult.Err(LirihError.TamperDetected("secretstream push failed"))
            }
            encrypted.add(out.copyOf(outLen[0].toInt()))
        }
        return LirihResult.Ok(SecretStreamEncrypted(header, encrypted))
    }

    override fun secretStreamDecryptChunks(
        key: ByteArray,
        header: ByteArray,
        encryptedChunks: List<ByteArray>,
    ): LirihResult<List<ByteArray>> {
        if (key.size != SodiumCrypto.KEY_BYTES ||
            header.size != SodiumCrypto.SECRETSTREAM_HEADER_BYTES
        ) {
            return LirihResult.Err(
                LirihError.InvalidEncoding("Invalid secretstream key or header length"),
            )
        }
        if (encryptedChunks.isEmpty()) {
            return LirihResult.Err(LirihError.TamperDetected("Empty secretstream"))
        }
        val state = SecretStream.State()
        if (raw.crypto_secretstream_xchacha20poly1305_init_pull(state, header, key) != 0) {
            return LirihResult.Err(LirihError.TamperDetected("secretstream init_pull failed"))
        }
        val decrypted = ArrayList<ByteArray>(encryptedChunks.size)
        var sawFinal = false
        for (i in encryptedChunks.indices) {
            if (sawFinal) {
                // I-3: trailing chunk after TAG_FINAL is tampering
                return LirihResult.Err(
                    LirihError.TamperDetected("Trailing chunk after secretstream TAG_FINAL"),
                )
            }
            val enc = encryptedChunks[i]
            if (enc.size < SodiumCrypto.SECRETSTREAM_ABYTES) {
                return LirihResult.Err(LirihError.TamperDetected("Truncated secretstream chunk"))
            }
            val out = ByteArray(enc.size - SodiumCrypto.SECRETSTREAM_ABYTES)
            val outLen = longArrayOf(0L)
            val tag = byteArrayOf(0)
            val rc =
                raw.crypto_secretstream_xchacha20poly1305_pull(
                    state,
                    out,
                    outLen,
                    tag,
                    enc,
                    enc.size.toLong(),
                    null,
                    0L,
                )
            if (rc != 0) {
                zeroMemory(out)
                return LirihResult.Err(
                    LirihError.TamperDetected("secretstream chunk authentication failed"),
                )
            }
            if (tag[0] == SecretStream.TAG_FINAL) {
                sawFinal = true
            }
            decrypted.add(out.copyOf(outLen[0].toInt()))
        }
        if (!sawFinal) {
            return LirihResult.Err(
                LirihError.TamperDetected("Secretstream truncated before TAG_FINAL"),
            )
        }
        return LirihResult.Ok(decrypted)
    }

    override fun ed25519KeypairFromSeed(seed32: ByteArray): LirihResult<Ed25519Keypair> {
        if (seed32.size != SodiumCrypto.ED25519_SEED_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Ed25519 seed must be 32 bytes"))
        }
        val pk = ByteArray(SodiumCrypto.ED25519_PUBLIC_KEY_BYTES)
        val sk = ByteArray(SodiumCrypto.ED25519_SECRET_KEY_BYTES)
        if (raw.crypto_sign_seed_keypair(pk, sk, seed32) != 0) {
            return LirihResult.Err(LirihError.TamperDetected("Ed25519 keypair derivation failed"))
        }
        return LirihResult.Ok(Ed25519Keypair(pk, sk))
    }

    override fun ed25519SignDetached(
        secretKey64: ByteArray,
        message: ByteArray,
    ): LirihResult<ByteArray> {
        if (secretKey64.size != SodiumCrypto.ED25519_SECRET_KEY_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Ed25519 sk must be 64 bytes"))
        }
        val sig = ByteArray(SodiumCrypto.ED25519_SIGNATURE_BYTES)
        if (raw.crypto_sign_detached(sig, null, message, message.size.toLong(), secretKey64) != 0) {
            return LirihResult.Err(LirihError.TamperDetected("Ed25519 signing failed"))
        }
        return LirihResult.Ok(sig)
    }

    override fun ed25519VerifyDetached(
        publicKey32: ByteArray,
        message: ByteArray,
        signature64: ByteArray,
    ): Boolean {
        if (publicKey32.size != SodiumCrypto.ED25519_PUBLIC_KEY_BYTES ||
            signature64.size != SodiumCrypto.ED25519_SIGNATURE_BYTES
        ) {
            return false
        }
        return raw.crypto_sign_verify_detached(
            signature64,
            message,
            message.size.toLong(),
            publicKey32,
        ) == 0
    }

    override fun x25519PublicKeyFromSecret(secretKey32: ByteArray): LirihResult<ByteArray> {
        if (secretKey32.size != SodiumCrypto.X25519_KEY_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("X25519 sk must be 32 bytes"))
        }
        val pk = ByteArray(SodiumCrypto.X25519_KEY_BYTES)
        if (raw.crypto_scalarmult_base(pk, secretKey32) != 0) {
            return LirihResult.Err(LirihError.TamperDetected("X25519 public key derivation failed"))
        }
        return LirihResult.Ok(pk)
    }

    override fun x25519ScalarMult(
        secretKey32: ByteArray,
        publicKey32: ByteArray,
    ): LirihResult<ByteArray> {
        if (secretKey32.size != SodiumCrypto.X25519_KEY_BYTES ||
            publicKey32.size != SodiumCrypto.X25519_KEY_BYTES
        ) {
            return LirihResult.Err(LirihError.InvalidEncoding("X25519 keys must be 32 bytes"))
        }
        val shared = ByteArray(SodiumCrypto.X25519_KEY_BYTES)
        if (raw.crypto_scalarmult(shared, secretKey32, publicKey32) != 0) {
            zeroMemory(shared)
            return LirihResult.Err(LirihError.TamperDetected("X25519 rejected low-order point"))
        }
        // Fail closed on all-zero shared secret
        if (constantTimeEquals(shared, ByteArray(SodiumCrypto.X25519_KEY_BYTES))) {
            return LirihResult.Err(LirihError.TamperDetected("X25519 produced all-zero secret"))
        }
        return LirihResult.Ok(shared)
    }

    override fun argon2idHash(
        password: ByteArray,
        salt16: ByteArray,
        opsLimit: Long,
        memLimitBytes: Long,
        outLength: Int,
    ): LirihResult<ByteArray> {
        if (salt16.size != SodiumCrypto.ARGON2_SALT_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Argon2id salt must be 16 bytes"))
        }
        val out = ByteArray(outLength)
        val rc =
            raw.crypto_pwhash(
                out,
                outLength.toLong(),
                password,
                password.size.toLong(),
                salt16,
                opsLimit,
                NativeLong(memLimitBytes),
                PwHash.Alg.PWHASH_ALG_ARGON2ID13.value,
            )
        if (rc != 0) {
            zeroMemory(out)
            return LirihResult.Err(LirihError.TamperDetected("Argon2id derivation failed"))
        }
        return LirihResult.Ok(out)
    }

    override fun blake2b(
        message: ByteArray,
        key: ByteArray?,
        outLength: Int,
    ): LirihResult<ByteArray> {
        if (outLength !in 16..64) {
            return LirihResult.Err(LirihError.InvalidEncoding("BLAKE2b outLength must be 16..64"))
        }
        if (key != null && key.size !in 16..64) {
            return LirihResult.Err(LirihError.InvalidEncoding("BLAKE2b key must be 16..64 bytes"))
        }
        val out = ByteArray(outLength)
        val rc =
            raw.crypto_generichash(
                out,
                outLength,
                message,
                message.size.toLong(),
                key,
                key?.size ?: 0,
            )
        if (rc != 0) {
            return LirihResult.Err(LirihError.TamperDetected("BLAKE2b hash failed"))
        }
        return LirihResult.Ok(out)
    }

    override fun sha256(message: ByteArray): ByteArray {
        val out = ByteArray(32)
        raw.crypto_hash_sha256(out, message, message.size.toLong())
        return out
    }

    override fun pad(
        data: ByteArray,
        blockSize: Int,
    ): LirihResult<ByteArray> {
        if (blockSize <= 0) {
            return LirihResult.Err(LirihError.InvalidEncoding("blockSize must be positive"))
        }
        // libsodium ISO/IEC 7816-4 padding adds at least 1 byte and rounds up to blockSize multiple
        val maxLen = ((data.size / blockSize) + 1) * blockSize
        val mem = Memory(maxLen.toLong())
        try {
            mem.clear()
            if (data.isNotEmpty()) {
                mem.write(0, data, 0, data.size)
            }
            val paddedLen = IntByReference(0)
            val rc =
                raw.sodium_pad(
                    paddedLen,
                    mem,
                    data.size,
                    blockSize,
                    maxLen,
                )
            if (rc != 0) {
                return LirihResult.Err(LirihError.InvalidEncoding("sodium_pad failed"))
            }
            return LirihResult.Ok(mem.getByteArray(0, paddedLen.value))
        } finally {
            mem.clear()
        }
    }

    override fun unpad(
        padded: ByteArray,
        blockSize: Int,
    ): LirihResult<ByteArray> {
        if (blockSize <= 0 || padded.isEmpty() || padded.size % blockSize != 0) {
            return LirihResult.Err(LirihError.TamperDetected("Invalid padded block length"))
        }
        val mem = Memory(padded.size.toLong())
        try {
            mem.write(0, padded, 0, padded.size)
            val unpaddedLen = IntByReference(0)
            val rc =
                raw.sodium_unpad(
                    unpaddedLen,
                    mem,
                    padded.size,
                    blockSize,
                )
            if (rc != 0) {
                return LirihResult.Err(LirihError.TamperDetected("sodium_unpad failed"))
            }
            return LirihResult.Ok(mem.getByteArray(0, unpaddedLen.value))
        } finally {
            mem.clear()
        }
    }

    override fun constantTimeEquals(
        a: ByteArray,
        b: ByteArray,
    ): Boolean {
        if (a.size != b.size) return false
        if (a.isEmpty()) return true
        return raw.sodium_memcmp(a, b, a.size) == 0
    }

    override fun zeroMemory(buffer: ByteArray) {
        if (buffer.isEmpty()) return
        // Best-effort zeroing on JVM heap array (I-5)
        buffer.fill(0)
    }

    init {
        // Verify expected libsodium constant sizes match our spec (I-3)
        check(AEAD.XCHACHA20POLY1305_IETF_KEYBYTES == SodiumCrypto.KEY_BYTES)
        check(AEAD.XCHACHA20POLY1305_IETF_NPUBBYTES == SodiumCrypto.AEAD_NONCE_BYTES)
        check(AEAD.XCHACHA20POLY1305_IETF_ABYTES == SodiumCrypto.AEAD_TAG_BYTES)
    }
}
