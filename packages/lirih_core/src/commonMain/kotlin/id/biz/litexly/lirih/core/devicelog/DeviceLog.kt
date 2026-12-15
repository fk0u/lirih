package id.biz.litexly.lirih.core.devicelog

import id.biz.litexly.lirih.core.ProtocolConstants
import id.biz.litexly.lirih.core.codec.BinaryReader
import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

public enum class DeviceLogEntryType(
    public val wireId: Int,
) {
    GENESIS(1),
    ADD_DEVICE(2),
    REVOKE_DEVICE(3),
    ROTATE_EPOCH(4),
    ANNOUNCE_VERSIONS(5),
    RECOVERY(6),
    ;

    public companion object {
        public fun fromWireId(id: Int): LirihResult<DeviceLogEntryType> =
            entries
                .firstOrNull { it.wireId == id }
                ?.let { LirihResult.Ok(it) }
                ?: LirihResult.Err(LirihError.InvalidEncoding("Unknown device log entry type: $id"))
    }
}

public class WrappedEpochKey(
    public val recipientDeviceId: Uuid16,
    public val nonce24: ByteArray,
    public val wrappedKey48: ByteArray,
)

public sealed interface DeviceLogPayload {
    public val type: DeviceLogEntryType

    public fun encode(): ByteArray

    public class Genesis(
        public val deviceId: Uuid16,
        public val signPub32: ByteArray,
        public val kexPub32: ByteArray,
        public val recoverySignPub32: ByteArray,
        public val maxV: Int,
        public val maxSuite: Int,
        public val encryptedDeviceName: ByteArray,
    ) : DeviceLogPayload {
        override val type: DeviceLogEntryType = DeviceLogEntryType.GENESIS

        override fun encode(): ByteArray {
            val w = BinaryWriter(128 + encryptedDeviceName.size)
            w.writeUuid(deviceId)
            w.writeBytes(signPub32)
            w.writeBytes(kexPub32)
            w.writeBytes(recoverySignPub32)
            w.writeU16(maxV)
            w.writeU16(maxSuite)
            w.writeU16Prefixed(encryptedDeviceName)
            return w.toByteArray()
        }
    }

    public class AddDevice(
        public val newDeviceId: Uuid16,
        public val newSignPub32: ByteArray,
        public val newKexPub32: ByteArray,
        public val probationUntilMs: Long,
        public val maxV: Int,
        public val maxSuite: Int,
        public val newDeviceAckSig64: ByteArray,
        public val encryptedDeviceName: ByteArray,
    ) : DeviceLogPayload {
        override val type: DeviceLogEntryType = DeviceLogEntryType.ADD_DEVICE

        override fun encode(): ByteArray {
            val w = BinaryWriter(170 + encryptedDeviceName.size)
            w.writeUuid(newDeviceId)
            w.writeBytes(newSignPub32)
            w.writeBytes(newKexPub32)
            w.writeU64(probationUntilMs)
            w.writeU16(maxV)
            w.writeU16(maxSuite)
            w.writeBytes(newDeviceAckSig64)
            w.writeU16Prefixed(encryptedDeviceName)
            return w.toByteArray()
        }
    }

    public class RevokeDevice(
        public val targetDeviceId: Uuid16,
        public val newEpoch: Long,
        public val wrappedKeys: List<WrappedEpochKey>,
    ) : DeviceLogPayload {
        override val type: DeviceLogEntryType = DeviceLogEntryType.REVOKE_DEVICE

        override fun encode(): ByteArray {
            val w = BinaryWriter(32 + wrappedKeys.size * 88)
            w.writeUuid(targetDeviceId)
            w.writeU32(newEpoch)
            w.writeU16(wrappedKeys.size)
            for (wk in wrappedKeys) {
                w.writeUuid(wk.recipientDeviceId)
                w.writeBytes(wk.nonce24)
                w.writeBytes(wk.wrappedKey48)
            }
            return w.toByteArray()
        }
    }

    public class RotateEpoch(
        public val newEpoch: Long,
        public val wrappedKeys: List<WrappedEpochKey>,
    ) : DeviceLogPayload {
        override val type: DeviceLogEntryType = DeviceLogEntryType.ROTATE_EPOCH

        override fun encode(): ByteArray {
            val w = BinaryWriter(16 + wrappedKeys.size * 88)
            w.writeU32(newEpoch)
            w.writeU16(wrappedKeys.size)
            for (wk in wrappedKeys) {
                w.writeUuid(wk.recipientDeviceId)
                w.writeBytes(wk.nonce24)
                w.writeBytes(wk.wrappedKey48)
            }
            return w.toByteArray()
        }
    }

    public class AnnounceVersions(
        public val maxV: Int,
        public val maxSuite: Int,
    ) : DeviceLogPayload {
        override val type: DeviceLogEntryType = DeviceLogEntryType.ANNOUNCE_VERSIONS

        override fun encode(): ByteArray {
            val w = BinaryWriter(4)
            w.writeU16(maxV)
            w.writeU16(maxSuite)
            return w.toByteArray()
        }
    }

    public class Recovery(
        public val newDeviceId: Uuid16,
        public val newSignPub32: ByteArray,
        public val newKexPub32: ByteArray,
        public val newEpoch: Long,
        public val newRecoverySignPub32: ByteArray,
        public val maxV: Int,
        public val maxSuite: Int,
        public val encryptedDeviceName: ByteArray,
    ) : DeviceLogPayload {
        override val type: DeviceLogEntryType = DeviceLogEntryType.RECOVERY

        override fun encode(): ByteArray {
            val w = BinaryWriter(140 + encryptedDeviceName.size)
            w.writeUuid(newDeviceId)
            w.writeBytes(newSignPub32)
            w.writeBytes(newKexPub32)
            w.writeU32(newEpoch)
            w.writeBytes(newRecoverySignPub32)
            w.writeU16(maxV)
            w.writeU16(maxSuite)
            w.writeU16Prefixed(encryptedDeviceName)
            return w.toByteArray()
        }
    }
}

public class SignedDeviceLogEntry(
    public val entryBytes: ByteArray,
    public val signature64: ByteArray,
) {
    public fun computeEntryHash(sodium: SodiumCrypto): LirihResult<ByteArray> =
        DomainCrypto.hash(sodium, DomainCrypto.LABEL_DEVICE_LOG_HASH, entryBytes + signature64)
}

public class DecodedDeviceLogEntry(
    public val v: Int,
    public val suite: Int,
    public val vaultId: Uuid16,
    public val idx: Long,
    public val prevHash32: ByteArray,
    public val timestampMs: Long,
    public val actorDeviceId: Uuid16,
    public val payload: DeviceLogPayload,
)

public enum class DeviceStatus {
    ACTIVE,
    PROBATION,
    REVOKED,
}

public class TrustedDevice(
    public val deviceId: Uuid16,
    public val signPub32: ByteArray,
    public val kexPub32: ByteArray,
    public val status: DeviceStatus,
    public val probationUntilMs: Long,
    public val maxV: Int,
    public val maxSuite: Int,
)

public class VerifiedDeviceLogState(
    public val vaultId: Uuid16,
    public val headIdx: Long,
    public val headHash32: ByteArray,
    public val currentEpoch: Long,
    public val recoverySignPub32: ByteArray,
    public val devices: Map<Uuid16, TrustedDevice>,
)

/** Device log codec, key wrapping, and hash-chain verifier (`spec/protocol.md` §6, §7, I-9, I-10). */
public object DeviceLog {
    public const val PROBATION_DURATION_MS: Long = 86_400_000L
    public const val WRAPPED_KEY_BYTES: Int = SodiumCrypto.KEY_BYTES + SodiumCrypto.AEAD_TAG_BYTES

    public fun computeDeviceAckDigest(
        sodium: SodiumCrypto,
        vaultId: Uuid16,
        idx: Long,
        newDeviceId: Uuid16,
        newSignPub32: ByteArray,
        newKexPub32: ByteArray,
    ): LirihResult<ByteArray> {
        val w = BinaryWriter(16 + 8 + 16 + 32 + 32)
        w.writeUuid(vaultId)
        w.writeU64(idx)
        w.writeUuid(newDeviceId)
        w.writeBytes(newSignPub32)
        w.writeBytes(newKexPub32)
        return DomainCrypto.hash(sodium, DomainCrypto.LABEL_DEVICE_ACK, w.toByteArray())
    }

    public fun wrapVaultKeyForDevice(
        sodium: SodiumCrypto,
        random: RandomSource,
        vaultId: Uuid16,
        newEpoch: Long,
        actorDeviceId: Uuid16,
        actorKexSk32: ByteArray,
        recipientDeviceId: Uuid16,
        recipientKexPub32: ByteArray,
        newVaultKey32: ByteArray,
    ): LirihResult<WrappedEpochKey> {
        val shared =
            when (val res = sodium.x25519ScalarMult(actorKexSk32, recipientKexPub32)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val ctx =
            BinaryWriter(16 + 4 + 16 + 16)
                .apply {
                    writeUuid(vaultId)
                    writeU32(newEpoch)
                    writeUuid(actorDeviceId)
                    writeUuid(recipientDeviceId)
                }.toByteArray()
        val wrapKey =
            when (val res = DomainCrypto.kdf(sodium, shared, DomainCrypto.LABEL_EPOCH_WRAP, ctx)) {
                is LirihResult.Ok -> {
                    res.value
                }

                is LirihResult.Err -> {
                    sodium.zeroMemory(shared)
                    return res
                }
            }
        try {
            val nonce = random.nextBytes(SodiumCrypto.AEAD_NONCE_BYTES)
            val aad =
                BinaryWriter(16 + 4 + 16)
                    .apply {
                        writeUuid(vaultId)
                        writeU32(newEpoch)
                        writeUuid(recipientDeviceId)
                    }.toByteArray()
            val ct =
                when (val res = sodium.aeadEncrypt(wrapKey, nonce, newVaultKey32, aad)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            return LirihResult.Ok(WrappedEpochKey(recipientDeviceId, nonce, ct))
        } finally {
            sodium.zeroMemory(shared)
            sodium.zeroMemory(wrapKey)
        }
    }

    public fun unwrapVaultKeyForDevice(
        sodium: SodiumCrypto,
        vaultId: Uuid16,
        newEpoch: Long,
        actorDeviceId: Uuid16,
        actorKexPub32: ByteArray,
        recipientDeviceId: Uuid16,
        recipientKexSk32: ByteArray,
        wrapped: WrappedEpochKey,
    ): LirihResult<ByteArray> {
        val shared =
            when (val res = sodium.x25519ScalarMult(recipientKexSk32, actorKexPub32)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val ctx =
            BinaryWriter(16 + 4 + 16 + 16)
                .apply {
                    writeUuid(vaultId)
                    writeU32(newEpoch)
                    writeUuid(actorDeviceId)
                    writeUuid(recipientDeviceId)
                }.toByteArray()
        val wrapKey =
            when (val res = DomainCrypto.kdf(sodium, shared, DomainCrypto.LABEL_EPOCH_WRAP, ctx)) {
                is LirihResult.Ok -> {
                    res.value
                }

                is LirihResult.Err -> {
                    sodium.zeroMemory(shared)
                    return res
                }
            }
        try {
            val aad =
                BinaryWriter(16 + 4 + 16)
                    .apply {
                        writeUuid(vaultId)
                        writeU32(newEpoch)
                        writeUuid(recipientDeviceId)
                    }.toByteArray()
            return sodium.aeadDecrypt(wrapKey, wrapped.nonce24, wrapped.wrappedKey48, aad)
        } finally {
            sodium.zeroMemory(shared)
            sodium.zeroMemory(wrapKey)
        }
    }

    public fun encodeAndSign(
        sodium: SodiumCrypto,
        vaultId: Uuid16,
        idx: Long,
        prevHash32: ByteArray,
        timestampMs: Long,
        actorDeviceId: Uuid16,
        payload: DeviceLogPayload,
        signingSecretKey64: ByteArray,
        v: Int = ProtocolConstants.PROTOCOL_VERSION,
        suite: Int = ProtocolConstants.CRYPTO_SUITE,
    ): LirihResult<SignedDeviceLogEntry> {
        require(prevHash32.size == SodiumCrypto.HASH_BYTES)
        val payloadBytes = payload.encode()
        val w = BinaryWriter(89 + payloadBytes.size)
        w.writeU16(v)
        w.writeU16(suite)
        w.writeUuid(vaultId)
        w.writeU64(idx)
        w.writeBytes(prevHash32)
        w.writeU64(timestampMs)
        w.writeUuid(actorDeviceId)
        w.writeU8(payload.type.wireId)
        w.writeU32Prefixed(payloadBytes)
        val entryBytes = w.toByteArray()
        return when (val sig = sodium.ed25519SignDetached(signingSecretKey64, entryBytes)) {
            is LirihResult.Err -> sig
            is LirihResult.Ok -> LirihResult.Ok(SignedDeviceLogEntry(entryBytes, sig.value))
        }
    }

    public fun decodeEntry(entryBytes: ByteArray): LirihResult<DecodedDeviceLogEntry> {
        val r = BinaryReader(entryBytes)
        val v =
            (r.readU16() as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("Truncated entry v"))
        val suite =
            (r.readU16() as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("Truncated entry suite"))
        // I-19: future v/suite -> UnsupportedVersion
        if (v > ProtocolConstants.PROTOCOL_VERSION || suite > ProtocolConstants.CRYPTO_SUITE) {
            return LirihResult.Err(LirihError.UnsupportedVersion(v, suite))
        }
        val vaultId =
            when (val res = r.readUuid()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val idx =
            when (val res = r.readU64()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val prevHash =
            when (val res = r.readBytes(SodiumCrypto.HASH_BYTES)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val ts =
            when (val res = r.readU64()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val actorId =
            when (val res = r.readUuid()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val typeRaw =
            when (val res = r.readU8()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val type =
            when (val res = DeviceLogEntryType.fromWireId(typeRaw)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val payloadBytes =
            when (val res = r.readU32Prefixed()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        when (val end = r.ensureFullyRead()) {
            is LirihResult.Err -> return end
            is LirihResult.Ok -> Unit
        }
        val payload =
            when (val res = decodePayload(type, payloadBytes)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        return LirihResult.Ok(DecodedDeviceLogEntry(v, suite, vaultId, idx, prevHash, ts, actorId, payload))
    }

    private fun decodePayload(
        type: DeviceLogEntryType,
        bytes: ByteArray,
    ): LirihResult<DeviceLogPayload> {
        val r = BinaryReader(bytes)
        val payload: DeviceLogPayload =
            when (type) {
                DeviceLogEntryType.GENESIS -> {
                    val devId =
                        (r.readUuid() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis deviceId"))
                    val signPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis signPub"))
                    val kexPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis kexPub"))
                    val recPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis recPub"))
                    val maxV = (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis maxV"))
                    val maxSuite =
                        (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis maxSuite"))
                    val encName =
                        (r.readU16Prefixed() as? LirihResult.Ok)?.value
                            ?: return LirihResult.Err(LirihError.InvalidEncoding("genesis encName"))
                    DeviceLogPayload.Genesis(devId, signPub, kexPub, recPub, maxV, maxSuite, encName)
                }

                DeviceLogEntryType.ADD_DEVICE -> {
                    val devId =
                        (r.readUuid() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add deviceId"))
                    val signPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add signPub"))
                    val kexPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add kexPub"))
                    val probUntil =
                        (r.readU64() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add probation"))
                    val maxV = (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add maxV"))
                    val maxSuite =
                        (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add maxSuite"))
                    val ackSig =
                        (r.readBytes(64) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add ackSig"))
                    val encName =
                        (r.readU16Prefixed() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("add encName"))
                    DeviceLogPayload.AddDevice(devId, signPub, kexPub, probUntil, maxV, maxSuite, ackSig, encName)
                }

                DeviceLogEntryType.REVOKE_DEVICE -> {
                    val target =
                        (r.readUuid() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("revoke target"))
                    val newEpoch =
                        (r.readU32() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("revoke epoch"))
                    val wrapped =
                        when (val res = readWrappedKeys(r)) {
                            is LirihResult.Ok -> res.value
                            is LirihResult.Err -> return res
                        }
                    DeviceLogPayload.RevokeDevice(target, newEpoch, wrapped)
                }

                DeviceLogEntryType.ROTATE_EPOCH -> {
                    val newEpoch =
                        (r.readU32() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("rotate epoch"))
                    val wrapped =
                        when (val res = readWrappedKeys(r)) {
                            is LirihResult.Ok -> res.value
                            is LirihResult.Err -> return res
                        }
                    DeviceLogPayload.RotateEpoch(newEpoch, wrapped)
                }

                DeviceLogEntryType.ANNOUNCE_VERSIONS -> {
                    val maxV =
                        (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("announce maxV"))
                    val maxSuite =
                        (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("announce maxSuite"))
                    DeviceLogPayload.AnnounceVersions(maxV, maxSuite)
                }

                DeviceLogEntryType.RECOVERY -> {
                    val devId =
                        (r.readUuid() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery deviceId"))
                    val signPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value
                            ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery signPub"))
                    val kexPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery kexPub"))
                    val newEpoch =
                        (r.readU32() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery epoch"))
                    val newRecPub =
                        (r.readBytes(32) as? LirihResult.Ok)?.value
                            ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery newRecPub"))
                    val maxV =
                        (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery maxV"))
                    val maxSuite =
                        (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery maxSuite"))
                    val encName =
                        (r.readU16Prefixed() as? LirihResult.Ok)?.value
                            ?: return LirihResult.Err(LirihError.InvalidEncoding("recovery encName"))
                    DeviceLogPayload.Recovery(devId, signPub, kexPub, newEpoch, newRecPub, maxV, maxSuite, encName)
                }
            }
        return when (val end = r.ensureFullyRead()) {
            is LirihResult.Err -> end
            is LirihResult.Ok -> LirihResult.Ok(payload)
        }
    }

    private fun readWrappedKeys(r: BinaryReader): LirihResult<List<WrappedEpochKey>> {
        val count =
            (r.readU16() as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("wrapped_count"))
        val out = ArrayList<WrappedEpochKey>(count)
        repeat(count) {
            val dev =
                (r.readUuid() as? LirihResult.Ok)?.value
                    ?: return LirihResult.Err(LirihError.InvalidEncoding("wrapped recipient"))
            val nonce =
                (r.readBytes(SodiumCrypto.AEAD_NONCE_BYTES) as? LirihResult.Ok)?.value
                    ?: return LirihResult.Err(LirihError.InvalidEncoding("wrapped nonce"))
            val ct =
                (r.readBytes(WRAPPED_KEY_BYTES) as? LirihResult.Ok)?.value
                    ?: return LirihResult.Err(LirihError.InvalidEncoding("wrapped ct"))
            out.add(WrappedEpochKey(dev, nonce, ct))
        }
        return LirihResult.Ok(out)
    }

    /** Verifies a full device log from genesis (idx 0) to head (I-6, I-9, I-10). */
    public fun verifyLog(
        sodium: SodiumCrypto,
        expectedVaultId: Uuid16,
        entries: List<SignedDeviceLogEntry>,
    ): LirihResult<VerifiedDeviceLogState> {
        if (entries.isEmpty()) {
            return LirihResult.Err(LirihError.InvalidEncoding("Device log cannot be empty"))
        }
        var currentState: VerifiedDeviceLogState? = null
        for (signed in entries) {
            currentState =
                when (val res = verifyNextEntry(sodium, expectedVaultId, currentState, signed)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
        }
        return LirihResult.Ok(currentState!!)
    }

    public fun verifyNextEntry(
        sodium: SodiumCrypto,
        expectedVaultId: Uuid16,
        previous: VerifiedDeviceLogState?,
        signed: SignedDeviceLogEntry,
    ): LirihResult<VerifiedDeviceLogState> {
        if (signed.signature64.size != SodiumCrypto.ED25519_SIGNATURE_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Invalid device log signature size"))
        }
        val decoded =
            when (val res = decodeEntry(signed.entryBytes)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        if (decoded.vaultId != expectedVaultId) {
            return LirihResult.Err(LirihError.CrossVaultSplice("Device log vault_id mismatch"))
        }

        val expectedIdx = if (previous == null) 0L else previous.headIdx + 1L
        if (decoded.idx < expectedIdx) {
            return LirihResult.Err(LirihError.RollbackOrReplayDetected("Device log idx rollback"))
        }
        if (decoded.idx > expectedIdx) {
            return LirihResult.Err(LirihError.SequenceGapDetected("Device log idx gap"))
        }

        val expectedPrevHash = previous?.headHash32 ?: ByteArray(SodiumCrypto.HASH_BYTES)
        if (!sodium.constantTimeEquals(decoded.prevHash32, expectedPrevHash)) {
            return LirihResult.Err(LirihError.ChainBreakDetected("Device log prev_hash mismatch"))
        }

        val entryHash =
            when (val res = signed.computeEntryHash(sodium)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }

        if (previous == null) {
            val genesis =
                decoded.payload as? DeviceLogPayload.Genesis
                    ?: return LirihResult.Err(LirihError.InvalidEncoding("First device log entry must be genesis"))
            if (decoded.actorDeviceId != genesis.deviceId) {
                return LirihResult.Err(LirihError.TamperDetected("Genesis actor must equal genesis device"))
            }
            if (!sodium.ed25519VerifyDetached(genesis.signPub32, signed.entryBytes, signed.signature64)) {
                return LirihResult.Err(LirihError.TamperDetected("Invalid genesis signature"))
            }
            val device =
                TrustedDevice(
                    deviceId = genesis.deviceId,
                    signPub32 = genesis.signPub32,
                    kexPub32 = genesis.kexPub32,
                    status = DeviceStatus.ACTIVE,
                    probationUntilMs = 0L,
                    maxV = genesis.maxV,
                    maxSuite = genesis.maxSuite,
                )
            return LirihResult.Ok(
                VerifiedDeviceLogState(
                    vaultId = expectedVaultId,
                    headIdx = 0L,
                    headHash32 = entryHash,
                    currentEpoch = 1L,
                    recoverySignPub32 = genesis.recoverySignPub32,
                    devices = mapOf(device.deviceId to device),
                ),
            )
        }

        val mutableDevices = previous.devices.toMutableMap()
        return when (val p = decoded.payload) {
            is DeviceLogPayload.Genesis -> {
                LirihResult.Err(LirihError.TamperDetected("Duplicate genesis entry"))
            }

            is DeviceLogPayload.Recovery -> {
                // ADR-0005: recovery reset must be signed by registered recovery signing key
                if (decoded.actorDeviceId != Uuid16.ZERO) {
                    return LirihResult.Err(LirihError.TamperDetected("Recovery actor must be ZERO"))
                }
                if (!sodium.ed25519VerifyDetached(previous.recoverySignPub32, signed.entryBytes, signed.signature64)) {
                    return LirihResult.Err(LirihError.TamperDetected("Invalid recovery signature"))
                }
                if (p.newEpoch != previous.currentEpoch + 1L) {
                    return LirihResult.Err(LirihError.EpochMismatch("Recovery must increment epoch by 1"))
                }
                for ((id, dev) in mutableDevices.entries.toList()) {
                    if (dev.status != DeviceStatus.REVOKED) {
                        mutableDevices[id] =
                            TrustedDevice(
                                dev.deviceId,
                                dev.signPub32,
                                dev.kexPub32,
                                DeviceStatus.REVOKED,
                                dev.probationUntilMs,
                                dev.maxV,
                                dev.maxSuite,
                            )
                    }
                }
                mutableDevices[p.newDeviceId] =
                    TrustedDevice(
                        p.newDeviceId,
                        p.newSignPub32,
                        p.newKexPub32,
                        DeviceStatus.ACTIVE,
                        0L,
                        p.maxV,
                        p.maxSuite,
                    )
                LirihResult.Ok(
                    VerifiedDeviceLogState(
                        vaultId = expectedVaultId,
                        headIdx = decoded.idx,
                        headHash32 = entryHash,
                        currentEpoch = p.newEpoch,
                        recoverySignPub32 = p.newRecoverySignPub32,
                        devices = mutableDevices,
                    ),
                )
            }

            is DeviceLogPayload.AddDevice -> {
                val actor = requireTrustedActor(sodium, previous, decoded, signed, allowProbation = false)
                if (actor is LirihResult.Err) return actor
                if (mutableDevices.containsKey(p.newDeviceId)) {
                    return LirihResult.Err(LirihError.TamperDetected("Device already exists in log"))
                }
                // I-9: enforce 24-hour minimum probation
                if (p.probationUntilMs < decoded.timestampMs + PROBATION_DURATION_MS) {
                    return LirihResult.Err(LirihError.ProbationViolation("Probation window < 24h"))
                }
                // Verify new device key possession ack
                val ackDigest =
                    when (
                        val res =
                            computeDeviceAckDigest(
                                sodium,
                                expectedVaultId,
                                decoded.idx,
                                p.newDeviceId,
                                p.newSignPub32,
                                p.newKexPub32,
                            )
                    ) {
                        is LirihResult.Ok -> res.value
                        is LirihResult.Err -> return res
                    }
                if (!sodium.ed25519VerifyDetached(p.newSignPub32, ackDigest, p.newDeviceAckSig64)) {
                    return LirihResult.Err(LirihError.TamperDetected("Invalid new device ack signature"))
                }
                mutableDevices[p.newDeviceId] =
                    TrustedDevice(
                        p.newDeviceId,
                        p.newSignPub32,
                        p.newKexPub32,
                        DeviceStatus.PROBATION,
                        p.probationUntilMs,
                        p.maxV,
                        p.maxSuite,
                    )
                LirihResult.Ok(
                    VerifiedDeviceLogState(
                        expectedVaultId,
                        decoded.idx,
                        entryHash,
                        previous.currentEpoch,
                        previous.recoverySignPub32,
                        mutableDevices,
                    ),
                )
            }

            is DeviceLogPayload.RevokeDevice -> {
                val actor = requireTrustedActor(sodium, previous, decoded, signed, allowProbation = false)
                if (actor is LirihResult.Err) return actor
                val target =
                    mutableDevices[p.targetDeviceId]
                        ?: return LirihResult.Err(LirihError.UnknownDevice("Cannot revoke unknown device"))
                if (target.status == DeviceStatus.REVOKED) {
                    return LirihResult.Err(LirihError.RevokedDevice("Device already revoked"))
                }
                if (p.newEpoch != previous.currentEpoch + 1L) {
                    return LirihResult.Err(LirihError.EpochMismatch("Revoke must increment epoch by 1"))
                }
                mutableDevices[p.targetDeviceId] =
                    TrustedDevice(
                        target.deviceId,
                        target.signPub32,
                        target.kexPub32,
                        DeviceStatus.REVOKED,
                        target.probationUntilMs,
                        target.maxV,
                        target.maxSuite,
                    )
                val remainingIds =
                    mutableDevices.values
                        .filter { it.status != DeviceStatus.REVOKED }
                        .map { it.deviceId }
                        .toSet()
                val wrappedIds = p.wrappedKeys.map { it.recipientDeviceId }.toSet()
                if (wrappedIds != remainingIds) {
                    return LirihResult.Err(
                        LirihError.EpochMismatch("Wrapped epoch keys must cover exactly the remaining devices"),
                    )
                }
                LirihResult.Ok(
                    VerifiedDeviceLogState(
                        expectedVaultId,
                        decoded.idx,
                        entryHash,
                        p.newEpoch,
                        previous.recoverySignPub32,
                        mutableDevices,
                    ),
                )
            }

            is DeviceLogPayload.RotateEpoch -> {
                val actor = requireTrustedActor(sodium, previous, decoded, signed, allowProbation = false)
                if (actor is LirihResult.Err) return actor
                if (p.newEpoch != previous.currentEpoch + 1L) {
                    return LirihResult.Err(LirihError.EpochMismatch("Rotate must increment epoch by 1"))
                }
                val activeIds =
                    mutableDevices.values
                        .filter { it.status != DeviceStatus.REVOKED }
                        .map { it.deviceId }
                        .toSet()
                if (p.wrappedKeys.map { it.recipientDeviceId }.toSet() != activeIds) {
                    return LirihResult.Err(
                        LirihError.EpochMismatch("Wrapped epoch keys must cover all non-revoked devices"),
                    )
                }
                LirihResult.Ok(
                    VerifiedDeviceLogState(
                        expectedVaultId,
                        decoded.idx,
                        entryHash,
                        p.newEpoch,
                        previous.recoverySignPub32,
                        mutableDevices,
                    ),
                )
            }

            is DeviceLogPayload.AnnounceVersions -> {
                val actorRes = requireTrustedActor(sodium, previous, decoded, signed, allowProbation = true)
                val actor =
                    when (actorRes) {
                        is LirihResult.Ok -> actorRes.value
                        is LirihResult.Err -> return actorRes
                    }
                mutableDevices[actor.deviceId] =
                    TrustedDevice(
                        actor.deviceId,
                        actor.signPub32,
                        actor.kexPub32,
                        actor.status,
                        actor.probationUntilMs,
                        p.maxV,
                        p.maxSuite,
                    )
                LirihResult.Ok(
                    VerifiedDeviceLogState(
                        expectedVaultId,
                        decoded.idx,
                        entryHash,
                        previous.currentEpoch,
                        previous.recoverySignPub32,
                        mutableDevices,
                    ),
                )
            }
        }
    }

    private fun requireTrustedActor(
        sodium: SodiumCrypto,
        previous: VerifiedDeviceLogState,
        decoded: DecodedDeviceLogEntry,
        signed: SignedDeviceLogEntry,
        allowProbation: Boolean,
    ): LirihResult<TrustedDevice> {
        val actor =
            previous.devices[decoded.actorDeviceId]
                ?: return LirihResult.Err(LirihError.UnknownDevice("Actor not in verified device log"))
        if (actor.status == DeviceStatus.REVOKED) {
            return LirihResult.Err(LirihError.RevokedDevice("Actor device has been revoked"))
        }
        // I-9: verify signature before trusting timestamp/probation
        if (!sodium.ed25519VerifyDetached(actor.signPub32, signed.entryBytes, signed.signature64)) {
            return LirihResult.Err(LirihError.TamperDetected("Invalid device log entry signature"))
        }
        // I-9: 24-hour probation restriction
        if (!allowProbation && actor.status == DeviceStatus.PROBATION && decoded.timestampMs < actor.probationUntilMs) {
            return LirihResult.Err(LirihError.ProbationViolation("Actor device is still in 24h probation"))
        }
        return LirihResult.Ok(actor)
    }
}
