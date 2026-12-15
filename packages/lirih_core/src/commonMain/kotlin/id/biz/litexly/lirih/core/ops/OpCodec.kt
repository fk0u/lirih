package id.biz.litexly.lirih.core.ops

import id.biz.litexly.lirih.core.ProtocolConstants
import id.biz.litexly.lirih.core.codec.BinaryReader
import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/** Op payload kinds (`spec/protocol.md` §5.1). */
public enum class OpKind(
    public val wireId: Int,
) {
    NOTE_UPSERT(1),
    NOTE_DELETE(2),
    SNAPSHOT(3),
    ATTACHMENT_REF(4),
    ;

    public companion object {
        public fun fromWireId(id: Int): LirihResult<OpKind> =
            entries
                .firstOrNull { it.wireId == id }
                ?.let { LirihResult.Ok(it) }
                ?: LirihResult.Err(LirihError.InvalidEncoding("Unknown op kind: $id"))
    }
}

/**
 * Fixed-layout 81-byte plaintext op header (`spec/protocol.md` §5.1, ADR-0006).
 *
 * Serves as both AEAD associated data (AAD) and prefix of the Ed25519 signed
 * payload (I-7).
 */
public class OpHeader(
    public val v: Int,
    public val suite: Int,
    public val vaultId: Uuid16,
    public val deviceId: Uuid16,
    public val seq: Long,
    public val prevHash: ByteArray,
    public val epoch: Long,
    public val kind: OpKind,
) {
    public fun encode(): ByteArray {
        require(prevHash.size == SodiumCrypto.HASH_BYTES) { "prevHash must be 32 bytes" }
        val writer = BinaryWriter(WIRE_SIZE)
        writer.writeU16(v)
        writer.writeU16(suite)
        writer.writeUuid(vaultId)
        writer.writeUuid(deviceId)
        writer.writeU64(seq)
        writer.writeBytes(prevHash)
        writer.writeU32(epoch)
        writer.writeU8(kind.wireId)
        return writer.toByteArray()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OpHeader) return false
        return v == other.v &&
            suite == other.suite &&
            vaultId == other.vaultId &&
            deviceId == other.deviceId &&
            seq == other.seq &&
            prevHash.contentEquals(other.prevHash) &&
            epoch == other.epoch &&
            kind == other.kind
    }

    override fun hashCode(): Int {
        var r = v
        r = 31 * r + suite
        r = 31 * r + vaultId.hashCode()
        r = 31 * r + deviceId.hashCode()
        r = 31 * r + seq.hashCode()
        r = 31 * r + prevHash.contentHashCode()
        r = 31 * r + epoch.hashCode()
        r = 31 * r + kind.hashCode()
        return r
    }

    override fun toString(): String = "OpHeader(v=$v, suite=$suite, seq=$seq, epoch=$epoch, kind=$kind)"

    public companion object {
        public const val WIRE_SIZE: Int = 81
        public const val MIN_BODY_SIZE: Int =
            SodiumCrypto.OP_PAD_BLOCK_SIZE + SodiumCrypto.AEAD_TAG_BYTES

        public fun decode(bytes: ByteArray): LirihResult<OpHeader> {
            if (bytes.size != WIRE_SIZE) {
                return LirihResult.Err(
                    LirihError.InvalidEncoding("Op header must be $WIRE_SIZE bytes, got ${bytes.size}"),
                )
            }
            val r = BinaryReader(bytes)
            val v =
                (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(
                    LirihError.InvalidEncoding("Failed to read v"),
                )
            val suite =
                (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(
                    LirihError.InvalidEncoding("Failed to read suite"),
                )
            // I-19: unknown future v/suite is stored as-is, never treated as tampering
            if (v > ProtocolConstants.PROTOCOL_VERSION || suite > ProtocolConstants.CRYPTO_SUITE) {
                return LirihResult.Err(LirihError.UnsupportedVersion(v, suite))
            }
            if (v == 0 || suite == 0) {
                return LirihResult.Err(LirihError.InvalidEncoding("v and suite must be >= 1"))
            }
            val vaultId =
                when (val res = r.readUuid()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val deviceId =
                when (val res = r.readUuid()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val seq =
                when (val res = r.readU64()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            if (seq < 1L) {
                return LirihResult.Err(LirihError.InvalidEncoding("Op seq must be >= 1"))
            }
            val prevHash =
                when (val res = r.readBytes(SodiumCrypto.HASH_BYTES)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val epoch =
                when (val res = r.readU32()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            if (epoch < 1L) {
                return LirihResult.Err(LirihError.InvalidEncoding("Op epoch must be >= 1"))
            }
            val kindRaw =
                when (val res = r.readU8()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val kind =
                when (val res = OpKind.fromWireId(kindRaw)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            return LirihResult.Ok(
                OpHeader(
                    v = v,
                    suite = suite,
                    vaultId = vaultId,
                    deviceId = deviceId,
                    seq = seq,
                    prevHash = prevHash,
                    epoch = epoch,
                    kind = kind,
                ),
            )
        }
    }
}

/** Wire representation of a signed, encrypted op (`spec/protocol.md` §5.2). */
public class SignedOp(
    public val headerBytes: ByteArray,
    public val nonce: ByteArray,
    public val body: ByteArray,
    public val signature: ByteArray,
) {
    public fun signedPayload(): ByteArray {
        val out = ByteArray(headerBytes.size + nonce.size + body.size)
        headerBytes.copyInto(out, 0)
        nonce.copyInto(out, headerBytes.size)
        body.copyInto(out, headerBytes.size + nonce.size)
        return out
    }

    public fun computeOpHash(sodium: SodiumCrypto): LirihResult<ByteArray> {
        val full = ByteArray(headerBytes.size + nonce.size + body.size + signature.size)
        var pos = 0
        headerBytes.copyInto(full, pos)
        pos += headerBytes.size
        nonce.copyInto(full, pos)
        pos += nonce.size
        body.copyInto(full, pos)
        pos += body.size
        signature.copyInto(full, pos)
        return DomainCrypto.hash(sodium, DomainCrypto.LABEL_OP_HASH, full)
    }
}

/** Expected chain state for one device when verifying incoming ops (I-8). */
public data class DeviceChainExpectation(
    public val vaultId: Uuid16,
    public val deviceSignPublicKey: ByteArray,
    public val isRevoked: Boolean,
    public val lastSeq: Long,
    public val lastOpHash: ByteArray?,
    public val lastEpoch: Long,
    public val vaultKeysByEpoch: Map<Long, ByteArray>,
)

/** Verified and decrypted op output. */
public class VerifiedOp(
    public val header: OpHeader,
    public val plaintext: ByteArray,
    public val opHash: ByteArray,
)

/** Encrypts, signs, verifies, and decrypts Lirih ops (`spec/protocol.md` §5). */
public object OpCrypto {
    public fun deriveItemKey(
        sodium: SodiumCrypto,
        vaultKey32: ByteArray,
        vaultId: Uuid16,
        deviceId: Uuid16,
        seq: Long,
    ): LirihResult<ByteArray> {
        val ctx = BinaryWriter(Uuid16.SIZE * 2 + 8)
        ctx.writeUuid(vaultId)
        ctx.writeUuid(deviceId)
        ctx.writeU64(seq)
        return DomainCrypto.kdf(sodium, vaultKey32, DomainCrypto.LABEL_ITEM_KEY, ctx.toByteArray())
    }

    public fun seal(
        sodium: SodiumCrypto,
        random: RandomSource,
        header: OpHeader,
        plaintextPayload: ByteArray,
        vaultKey32: ByteArray,
        deviceSignSecretKey64: ByteArray,
    ): LirihResult<SignedOp> {
        val headerBytes = header.encode()
        val itemKey =
            when (val res = deriveItemKey(sodium, vaultKey32, header.vaultId, header.deviceId, header.seq)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        try {
            // I-7: pad payload to 256-byte multiple before encryption
            val padded =
                when (val res = sodium.pad(plaintextPayload, SodiumCrypto.OP_PAD_BLOCK_SIZE)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val nonce = random.nextBytes(SodiumCrypto.AEAD_NONCE_BYTES)
            val body =
                when (val res = sodium.aeadEncrypt(itemKey, nonce, padded, headerBytes)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val signedBytes = ByteArray(headerBytes.size + nonce.size + body.size)
            headerBytes.copyInto(signedBytes, 0)
            nonce.copyInto(signedBytes, headerBytes.size)
            body.copyInto(signedBytes, headerBytes.size + nonce.size)
            val sig =
                when (val res = sodium.ed25519SignDetached(deviceSignSecretKey64, signedBytes)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            return LirihResult.Ok(SignedOp(headerBytes, nonce, body, sig))
        } finally {
            // I-5: zero derived item key after use
            sodium.zeroMemory(itemKey)
        }
    }

    /**
     * Verifies and decrypts [op] strictly in the 9-step order of `spec/protocol.md` §5.3.
     * Fails closed on every violation (I-6, I-7, I-8, I-9, I-10).
     */
    public fun verifyAndOpen(
        sodium: SodiumCrypto,
        op: SignedOp,
        expectation: DeviceChainExpectation,
        knownHashAtSameSeq: ByteArray? = null,
    ): LirihResult<VerifiedOp> {
        // 1. Framing
        if (op.headerBytes.size != OpHeader.WIRE_SIZE ||
            op.nonce.size != SodiumCrypto.AEAD_NONCE_BYTES ||
            op.signature.size != SodiumCrypto.ED25519_SIGNATURE_BYTES ||
            op.body.size < OpHeader.MIN_BODY_SIZE ||
            (op.body.size - SodiumCrypto.AEAD_TAG_BYTES) % SodiumCrypto.OP_PAD_BLOCK_SIZE != 0
        ) {
            return LirihResult.Err(LirihError.InvalidEncoding("Invalid op framing or padding alignment"))
        }

        // 2. Decode header & check version (I-19)
        val header =
            when (val res = OpHeader.decode(op.headerBytes)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }

        // 3. Vault binding (I-7, I-8)
        if (header.vaultId != expectation.vaultId) {
            return LirihResult.Err(LirihError.CrossVaultSplice("Op vault_id mismatch"))
        }

        // 4. Device membership & revocation (I-9, I-10)
        if (expectation.isRevoked) {
            return LirihResult.Err(LirihError.RevokedDevice("Op signed by revoked device"))
        }

        // 5. Ed25519 signature over header || nonce || body (I-7)
        if (!sodium.ed25519VerifyDetached(expectation.deviceSignPublicKey, op.signedPayload(), op.signature)) {
            return LirihResult.Err(LirihError.TamperDetected("Invalid Ed25519 op signature"))
        }

        val opHash =
            when (val res = op.computeOpHash(sodium)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }

        // 6. Strict seq == last_seq + 1 (I-8)
        val expectedSeq = expectation.lastSeq + 1L
        if (header.seq < expectedSeq) {
            if (knownHashAtSameSeq != null && !sodium.constantTimeEquals(knownHashAtSameSeq, opHash)) {
                return LirihResult.Err(LirihError.ForkDetected("Conflicting op hash at existing seq=${header.seq}"))
            }
            return LirihResult.Err(
                LirihError.RollbackOrReplayDetected("Op seq=${header.seq} <= lastSeq=${expectation.lastSeq}"),
            )
        }
        if (header.seq > expectedSeq) {
            return LirihResult.Err(
                LirihError.SequenceGapDetected("Expected seq=$expectedSeq, got ${header.seq}"),
            )
        }

        // 7. Hash chain check via constant-time compare (I-8)
        val expectedPrev =
            if (header.seq == 1L) {
                ByteArray(SodiumCrypto.HASH_BYTES)
            } else {
                expectation.lastOpHash ?: return LirihResult.Err(
                    LirihError.ChainBreakDetected("Missing previous op hash for seq=${header.seq}"),
                )
            }
        if (!sodium.constantTimeEquals(header.prevHash, expectedPrev)) {
            return LirihResult.Err(LirihError.ChainBreakDetected("prev_hash mismatch at seq=${header.seq}"))
        }

        // 8. Epoch validity (I-8, I-10)
        if (header.epoch < expectation.lastEpoch) {
            return LirihResult.Err(
                LirihError.EpochMismatch("Op epoch=${header.epoch} regressed below ${expectation.lastEpoch}"),
            )
        }
        val vaultKey =
            expectation.vaultKeysByEpoch[header.epoch]
                ?: return LirihResult.Err(LirihError.EpochMismatch("Unknown vault key for epoch=${header.epoch}"))

        // 9. Derive item key, AEAD decrypt (AAD = header), unpad (I-7)
        val itemKey =
            when (val res = deriveItemKey(sodium, vaultKey, header.vaultId, header.deviceId, header.seq)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        try {
            val padded =
                when (val res = sodium.aeadDecrypt(itemKey, op.nonce, op.body, op.headerBytes)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val plaintext =
                when (val res = sodium.unpad(padded, SodiumCrypto.OP_PAD_BLOCK_SIZE)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            return LirihResult.Ok(VerifiedOp(header, plaintext, opHash))
        } finally {
            // I-5: zero derived item key after use
            sodium.zeroMemory(itemKey)
        }
    }
}
