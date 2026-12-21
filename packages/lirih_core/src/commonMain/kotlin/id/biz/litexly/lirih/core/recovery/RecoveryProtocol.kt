package id.biz.litexly.lirih.core.recovery

import id.biz.litexly.lirih.core.ProtocolConstants
import id.biz.litexly.lirih.core.codec.BinaryReader
import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.Ed25519Keypair
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/** Decrypted payload stored inside the server-side recovery blob (`spec/protocol.md` §10.2). */
public class RecoveryPayload(
    public val epoch: Long,
    public val vaultKey32: ByteArray,
    public val deviceLogIdx: Long,
    public val deviceLogHeadHash32: ByteArray,
) {
    public fun encode(): ByteArray {
        val w = BinaryWriter(PLAINTEXT_BYTES)
        w.writeU32(epoch)
        w.writeBytes(vaultKey32)
        w.writeU64(deviceLogIdx)
        w.writeBytes(deviceLogHeadHash32)
        return w.toByteArray()
    }

    override fun toString(): String = "RecoveryPayload(epoch=$epoch, redacted)"

    public companion object {
        public const val PLAINTEXT_BYTES: Int = 4 + 32 + 8 + 32

        public fun decode(bytes: ByteArray): LirihResult<RecoveryPayload> {
            if (bytes.size != PLAINTEXT_BYTES) {
                return LirihResult.Err(LirihError.InvalidEncoding("Recovery payload must be $PLAINTEXT_BYTES bytes"))
            }
            val r = BinaryReader(bytes)
            val epoch = (r.readU32() as LirihResult.Ok).value
            val vk = (r.readBytes(SodiumCrypto.KEY_BYTES) as LirihResult.Ok).value
            val idx = (r.readU64() as LirihResult.Ok).value
            val head = (r.readBytes(SodiumCrypto.HASH_BYTES) as LirihResult.Ok).value
            return LirihResult.Ok(RecoveryPayload(epoch, vk, idx, head))
        }
    }
}

/**
 * Recovery Key derivation (ADR-0005), BIP39 24-word encoding, and encrypted
 * recovery blob framing (`spec/protocol.md` §10).
 */
public object RecoveryProtocol {
    public const val BLOB_WIRE_SIZE: Int =
        2 + 2 + SodiumCrypto.AEAD_NONCE_BYTES + RecoveryPayload.PLAINTEXT_BYTES + SodiumCrypto.AEAD_TAG_BYTES

    public fun deriveRecoveryEncKey(
        sodium: SodiumCrypto,
        recoveryKey32: ByteArray,
        vaultId: Uuid16,
    ): LirihResult<ByteArray> = DomainCrypto.kdf(sodium, recoveryKey32, DomainCrypto.LABEL_RECOVERY_ENC_KEY, vaultId.toByteArray())

    /** Derives the Ed25519 Recovery Signing Keypair registered on the server (ADR-0005). */
    public fun deriveRecoverySigningKeypair(
        sodium: SodiumCrypto,
        recoveryKey32: ByteArray,
        vaultId: Uuid16,
    ): LirihResult<Ed25519Keypair> {
        val seed =
            when (val res = DomainCrypto.kdf(sodium, recoveryKey32, DomainCrypto.LABEL_RECOVERY_SIGN_KEY, vaultId.toByteArray())) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        try {
            return sodium.ed25519KeypairFromSeed(seed)
        } finally {
            sodium.zeroMemory(seed)
        }
    }

    public fun encryptRecoveryBlob(
        sodium: SodiumCrypto,
        random: RandomSource,
        vaultId: Uuid16,
        recoveryKey32: ByteArray,
        payload: RecoveryPayload,
    ): LirihResult<ByteArray> {
        val encKey =
            when (val res = deriveRecoveryEncKey(sodium, recoveryKey32, vaultId)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        try {
            val nonce = random.nextBytes(SodiumCrypto.AEAD_NONCE_BYTES)
            val aad = DomainCrypto.domainInput(DomainCrypto.LABEL_RECOVERY_BLOB, vaultId.toByteArray())
            val ct =
                when (val res = sodium.aeadEncrypt(encKey, nonce, payload.encode(), aad)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val w = BinaryWriter(BLOB_WIRE_SIZE)
            w.writeU16(ProtocolConstants.PROTOCOL_VERSION)
            w.writeU16(ProtocolConstants.CRYPTO_SUITE)
            w.writeBytes(nonce)
            w.writeBytes(ct)
            return LirihResult.Ok(w.toByteArray())
        } finally {
            sodium.zeroMemory(encKey)
        }
    }

    public fun decryptRecoveryBlob(
        sodium: SodiumCrypto,
        vaultId: Uuid16,
        recoveryKey32: ByteArray,
        blobBytes: ByteArray,
    ): LirihResult<RecoveryPayload> {
        if (blobBytes.size != BLOB_WIRE_SIZE) {
            return LirihResult.Err(LirihError.InvalidEncoding("Recovery blob must be $BLOB_WIRE_SIZE bytes"))
        }
        val r = BinaryReader(blobBytes)
        val v = (r.readU16() as LirihResult.Ok).value
        val suite = (r.readU16() as LirihResult.Ok).value
        if (v > ProtocolConstants.PROTOCOL_VERSION || suite > ProtocolConstants.CRYPTO_SUITE) {
            return LirihResult.Err(LirihError.UnsupportedVersion(v, suite))
        }
        val nonce = (r.readBytes(SodiumCrypto.AEAD_NONCE_BYTES) as LirihResult.Ok).value
        val ct = (r.readBytes(RecoveryPayload.PLAINTEXT_BYTES + SodiumCrypto.AEAD_TAG_BYTES) as LirihResult.Ok).value
        val encKey =
            when (val res = deriveRecoveryEncKey(sodium, recoveryKey32, vaultId)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        try {
            val aad = DomainCrypto.domainInput(DomainCrypto.LABEL_RECOVERY_BLOB, vaultId.toByteArray())
            val pt =
                when (val res = sodium.aeadDecrypt(encKey, nonce, ct, aad)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            return RecoveryPayload.decode(pt)
        } finally {
            sodium.zeroMemory(encKey)
        }
    }

    /** Encodes a 256-bit Recovery Key into a standard 24-word BIP39 English mnemonic. */
    public fun entropyToMnemonic(
        sodium: SodiumCrypto,
        entropy32: ByteArray,
    ): LirihResult<List<String>> = entropyToMnemonicWithSha256(entropy32) { sodium.sha256(it) }

    /**
     * Platform-neutral BIP39 24-word encoder accepting a SHA-256 function (used on
     * platforms without bundled native `libsodium` such as Android dev builds).
     */
    public fun entropyToMnemonicWithSha256(
        entropy32: ByteArray,
        sha256: (ByteArray) -> ByteArray,
    ): LirihResult<List<String>> {
        if (entropy32.size != 32) {
            return LirihResult.Err(LirihError.InvalidEncoding("BIP39 24-word entropy must be 32 bytes"))
        }
        val checksumByte = sha256(entropy32)[0].toInt() and 0xFF
        val bits = BooleanArray(264)
        for (i in 0 until 32) {
            val b = entropy32[i].toInt() and 0xFF
            for (bit in 0 until 8) {
                bits[i * 8 + bit] = ((b ushr (7 - bit)) and 1) == 1
            }
        }
        for (bit in 0 until 8) {
            bits[256 + bit] = ((checksumByte ushr (7 - bit)) and 1) == 1
        }
        val words = ArrayList<String>(24)
        for (w in 0 until 24) {
            var idx = 0
            for (bit in 0 until 11) {
                idx = (idx shl 1) or if (bits[w * 11 + bit]) 1 else 0
            }
            words.add(Bip39Wordlist.ENGLISH[idx])
        }
        return LirihResult.Ok(words)
    }

    /** Decodes and checksum-verifies a 24-word BIP39 English mnemonic back into 32 bytes. */
    public fun mnemonicToEntropy(
        sodium: SodiumCrypto,
        words: List<String>,
    ): LirihResult<ByteArray> {
        if (words.size != 24) {
            return LirihResult.Err(LirihError.InvalidMnemonic("Recovery mnemonic must have 24 words"))
        }
        val bits = BooleanArray(264)
        for (w in 0 until 24) {
            val normalized = words[w].trim().lowercase()
            val idx =
                Bip39Wordlist.INDEX_MAP[normalized]
                    ?: return LirihResult.Err(LirihError.InvalidMnemonic("Unknown BIP39 word at position ${w + 1}"))
            for (bit in 0 until 11) {
                bits[w * 11 + bit] = ((idx ushr (10 - bit)) and 1) == 1
            }
        }
        val entropy = ByteArray(32)
        for (i in 0 until 32) {
            var b = 0
            for (bit in 0 until 8) {
                b = (b shl 1) or if (bits[i * 8 + bit]) 1 else 0
            }
            entropy[i] = b.toByte()
        }
        var checksum = 0
        for (bit in 0 until 8) {
            checksum = (checksum shl 1) or if (bits[256 + bit]) 1 else 0
        }
        val expectedChecksum = sodium.sha256(entropy)[0].toInt() and 0xFF
        if (checksum != expectedChecksum) {
            sodium.zeroMemory(entropy)
            return LirihResult.Err(LirihError.InvalidMnemonic("BIP39 checksum mismatch"))
        }
        return LirihResult.Ok(entropy)
    }
}
