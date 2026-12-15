package id.biz.litexly.lirih.core.sync

import id.biz.litexly.lirih.core.ProtocolConstants
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.Ed25519Keypair
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.crypto.X25519Keypair
import id.biz.litexly.lirih.core.devicelog.DeviceLog
import id.biz.litexly.lirih.core.devicelog.DeviceLogPayload
import id.biz.litexly.lirih.core.devicelog.DeviceStatus
import id.biz.litexly.lirih.core.devicelog.SignedDeviceLogEntry
import id.biz.litexly.lirih.core.devicelog.VerifiedDeviceLogState
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.hlc.HlcTimestamp
import id.biz.litexly.lirih.core.ops.DeviceChainExpectation
import id.biz.litexly.lirih.core.ops.OpCrypto
import id.biz.litexly.lirih.core.ops.OpHeader
import id.biz.litexly.lirih.core.ops.OpKind
import id.biz.litexly.lirih.core.ops.SignedOp

/**
 * Offline-first, zero-trust client sync engine (`spec/protocol.md` §5, §6, §7).
 *
 * Verifies every device-log entry and every op against cryptographic chains
 * before applying any state. Never silently repairs or skips security errors
 * (I-6, I-7, I-8, I-9, I-10).
 */
public class SyncEngine(
    private val sodium: SodiumCrypto,
    private val random: RandomSource,
    private val transport: SyncTransport,
    public val vaultId: Uuid16,
    public val selfDeviceId: Uuid16,
    private val selfSignKeypair: Ed25519Keypair,
    private val selfKexKeypair: X25519Keypair,
    initialDeviceLogState: VerifiedDeviceLogState,
    initialVaultKeysByEpoch: Map<Long, ByteArray>,
    initialTimeMs: Long = 0L,
) {
    public var deviceLogState: VerifiedDeviceLogState = initialDeviceLogState
        private set

    private val vaultKeysByEpoch: MutableMap<Long, ByteArray> =
        initialVaultKeysByEpoch.mapValues { it.value.copyOf() }.toMutableMap()

    private val lastSeqByDevice: MutableMap<Uuid16, Long> = LinkedHashMap()
    private val lastHashByDevice: MutableMap<Uuid16, ByteArray> = LinkedHashMap()
    private val lastEpochByDevice: MutableMap<Uuid16, Long> = LinkedHashMap()
    private val opHashesByDeviceAndSeq: MutableMap<Pair<Uuid16, Long>, ByteArray> = LinkedHashMap()

    private val pendingLocalOps: MutableList<SignedOp> = mutableListOf()
    private val unsupportedRawOps: MutableList<SignedOp> = mutableListOf()

    public val noteStore: LwwNoteStore = LwwNoteStore()

    public var hlc: HlcTimestamp = HlcTimestamp(initialTimeMs, 0L, selfDeviceId)
        private set

    public fun currentVaultKey(): ByteArray? = vaultKeysByEpoch[deviceLogState.currentEpoch]?.copyOf()

    public fun unsupportedOps(): List<SignedOp> = unsupportedRawOps.toList()

    /**
     * Pulls and cryptographically verifies the full device log from [transport].
     *
     * Rejects stale/rolled-back logs, tampered entries, unknown signers, and
     * probation violations (I-9). Automatically unwraps new epoch Vault Keys
     * addressed to [selfDeviceId] (I-10).
     */
    public fun syncDeviceLog(): LirihResult<VerifiedDeviceLogState> {
        val entries = transport.fetchDeviceLog(vaultId)
        if (entries.isEmpty()) {
            return LirihResult.Err(LirihError.RollbackOrReplayDetected("Server served empty device log"))
        }
        val verified =
            when (val res = DeviceLog.verifyLog(sodium, vaultId, entries)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        // I-9: detect stale or rolled-back device log compared to our verified head
        if (verified.headIdx < deviceLogState.headIdx) {
            return LirihResult.Err(
                LirihError.RollbackOrReplayDetected(
                    "Server served stale device log headIdx=${verified.headIdx} < local ${deviceLogState.headIdx}",
                ),
            )
        }
        if (verified.headIdx == deviceLogState.headIdx &&
            !sodium.constantTimeEquals(verified.headHash32, deviceLogState.headHash32)
        ) {
            return LirihResult.Err(
                LirihError.ForkDetected("Server served forked device log at headIdx=${verified.headIdx}"),
            )
        }

        // Unwrap any new epoch keys addressed to selfDeviceId from newly seen entries
        if (verified.headIdx > deviceLogState.headIdx) {
            val newStart = (deviceLogState.headIdx + 1L).toInt()
            for (i in newStart until entries.size) {
                val decoded =
                    when (val res = DeviceLog.decodeEntry(entries[i].entryBytes)) {
                        is LirihResult.Ok -> res.value
                        is LirihResult.Err -> return res
                    }
                val wrappedList =
                    when (val p = decoded.payload) {
                        is DeviceLogPayload.RevokeDevice -> p.newEpoch to p.wrappedKeys
                        is DeviceLogPayload.RotateEpoch -> p.newEpoch to p.wrappedKeys
                        else -> null
                    }
                if (wrappedList != null) {
                    val (newEpoch, keys) = wrappedList
                    val mine = keys.firstOrNull { it.recipientDeviceId == selfDeviceId }
                    if (mine != null && !vaultKeysByEpoch.containsKey(newEpoch)) {
                        val actor =
                            verified.devices[decoded.actorDeviceId]
                                ?: return LirihResult.Err(LirihError.UnknownDevice("Unknown epoch rotation actor"))
                        val unwrapped =
                            when (
                                val res =
                                    DeviceLog.unwrapVaultKeyForDevice(
                                        sodium = sodium,
                                        vaultId = vaultId,
                                        newEpoch = newEpoch,
                                        actorDeviceId = decoded.actorDeviceId,
                                        actorKexPub32 = actor.kexPub32,
                                        recipientDeviceId = selfDeviceId,
                                        recipientKexSk32 = selfKexKeypair.secretKey,
                                        wrapped = mine,
                                    )
                            ) {
                                is LirihResult.Ok -> res.value
                                is LirihResult.Err -> return res
                            }
                        vaultKeysByEpoch[newEpoch] = unwrapped
                    }
                }
            }
        }

        deviceLogState = verified
        return LirihResult.Ok(verified)
    }

    /** Appends a local note upsert offline, sealing it with the current epoch key. */
    public fun createLocalNoteUpsert(
        noteId: String,
        title: String?,
        body: String?,
        nowMs: Long,
    ): LirihResult<SignedOp> =
        createLocalOp(
            kind = OpKind.NOTE_UPSERT,
            noteId = noteId,
            title = title,
            body = body,
            deleted = false,
            nowMs = nowMs,
        )

    /** Appends a local note tombstone delete offline. */
    public fun createLocalNoteDelete(
        noteId: String,
        nowMs: Long,
    ): LirihResult<SignedOp> =
        createLocalOp(
            kind = OpKind.NOTE_DELETE,
            noteId = noteId,
            title = null,
            body = null,
            deleted = true,
            nowMs = nowMs,
        )

    private fun createLocalOp(
        kind: OpKind,
        noteId: String,
        title: String?,
        body: String?,
        deleted: Boolean,
        nowMs: Long,
    ): LirihResult<SignedOp> {
        val selfDev =
            deviceLogState.devices[selfDeviceId]
                ?: return LirihResult.Err(LirihError.UnknownDevice("Self device missing from device log"))
        if (selfDev.status == DeviceStatus.REVOKED) {
            return LirihResult.Err(LirihError.RevokedDevice("Self device is revoked"))
        }
        val epoch = deviceLogState.currentEpoch
        val vaultKey =
            vaultKeysByEpoch[epoch]
                ?: return LirihResult.Err(LirihError.EpochMismatch("Missing vault key for current epoch=$epoch"))

        val nextHlc = HlcTimestamp.tickLocal(hlc, nowMs, selfDeviceId)
        val payload =
            NoteOpPayload(
                schema = NoteOpPayload.SCHEMA_V1,
                noteId = noteId,
                hlcPhysicalMs = nextHlc.physicalMs,
                hlcLogical = nextHlc.logical,
                hlcDeviceIdHex = nextHlc.deviceId.toHex(),
                title = title,
                body = body,
                deleted = deleted,
            )

        val nextSeq = (lastSeqByDevice[selfDeviceId] ?: 0L) + 1L
        val prevHash = lastHashByDevice[selfDeviceId] ?: ByteArray(SodiumCrypto.HASH_BYTES)
        val header =
            OpHeader(
                v = ProtocolConstants.PROTOCOL_VERSION,
                suite = ProtocolConstants.CRYPTO_SUITE,
                vaultId = vaultId,
                deviceId = selfDeviceId,
                seq = nextSeq,
                prevHash = prevHash,
                epoch = epoch,
                kind = kind,
            )
        val signedOp =
            when (val res = OpCrypto.seal(sodium, random, header, payload.encodeToBytes(), vaultKey, selfSignKeypair.secretKey)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val opHash =
            when (val res = signedOp.computeOpHash(sodium)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }

        hlc = nextHlc
        lastSeqByDevice[selfDeviceId] = nextSeq
        lastHashByDevice[selfDeviceId] = opHash
        lastEpochByDevice[selfDeviceId] = epoch
        opHashesByDeviceAndSeq[selfDeviceId to nextSeq] = opHash
        noteStore.apply(payload, nextHlc)
        pendingLocalOps.add(signedOp)
        return LirihResult.Ok(signedOp)
    }

    /** Pushes all locally queued offline ops to [transport]. */
    public fun pushPendingOps(): LirihResult<Int> {
        var pushed = 0
        while (pendingLocalOps.isNotEmpty()) {
            val op = pendingLocalOps.first()
            when (val res = transport.pushOp(vaultId, op)) {
                is LirihResult.Err -> {
                    return res
                }

                is LirihResult.Ok -> {
                    pendingLocalOps.removeAt(0)
                    pushed++
                }
            }
        }
        return LirihResult.Ok(pushed)
    }

    /**
     * Pulls remote ops from [transport], verifies every single one strictly
     * against the verified device log and per-device chains, and applies valid
     * payloads to [noteStore].
     *
     * Fails closed on the first security violation (I-6, I-7, I-8, I-9, I-10).
     */
    public fun pullAndVerifyOps(nowMs: Long): LirihResult<Int> {
        val fetched = transport.fetchOps(vaultId, lastSeqByDevice.toMap())
        var applied = 0
        for (op in fetched) {
            // Pre-decode header to identify sender device and catch UnsupportedVersion (I-19)
            val header =
                when (val res = OpHeader.decode(op.headerBytes)) {
                    is LirihResult.Ok -> {
                        res.value
                    }

                    is LirihResult.Err -> {
                        if (res.error is LirihError.UnsupportedVersion) {
                            // I-19: store raw record and prompt update; not an attack
                            unsupportedRawOps.add(op)
                            return res
                        }
                        return res
                    }
                }

            // Skip our own already-applied local ops if server echoes them back with identical hash
            val existingHash = opHashesByDeviceAndSeq[header.deviceId to header.seq]
            if (header.deviceId == selfDeviceId && existingHash != null) {
                val incomingHash =
                    when (val res = op.computeOpHash(sodium)) {
                        is LirihResult.Ok -> res.value
                        is LirihResult.Err -> return res
                    }
                if (sodium.constantTimeEquals(existingHash, incomingHash)) {
                    continue
                }
                // Different hash at our own seq -> server forged/forked our chain!
                return LirihResult.Err(
                    LirihError.ForkDetected("Server served forged op for self device at seq=${header.seq}"),
                )
            }

            // I-9: refuse any device not proven by the verified device log
            val device =
                deviceLogState.devices[header.deviceId]
                    ?: return LirihResult.Err(LirihError.UnknownDevice("Op from device not in verified device log"))

            val expectation =
                DeviceChainExpectation(
                    vaultId = vaultId,
                    deviceSignPublicKey = device.signPub32,
                    isRevoked = device.status == DeviceStatus.REVOKED,
                    lastSeq = lastSeqByDevice[header.deviceId] ?: 0L,
                    lastOpHash = lastHashByDevice[header.deviceId],
                    lastEpoch = lastEpochByDevice[header.deviceId] ?: 1L,
                    vaultKeysByEpoch = vaultKeysByEpoch,
                )

            val verified =
                when (val res = OpCrypto.verifyAndOpen(sodium, op, expectation, existingHash)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }

            val payload =
                when (val res = NoteOpPayload.decodeFromBytes(verified.plaintext)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val remoteHlc =
                when (val res = payload.toHlc()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val mergedHlc =
                when (val res = HlcTimestamp.receiveRemote(hlc, remoteHlc, nowMs, selfDeviceId)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }

            hlc = mergedHlc
            lastSeqByDevice[header.deviceId] = verified.header.seq
            lastHashByDevice[header.deviceId] = verified.opHash
            lastEpochByDevice[header.deviceId] = verified.header.epoch
            opHashesByDeviceAndSeq[header.deviceId to verified.header.seq] = verified.opHash
            noteStore.apply(payload, remoteHlc)
            applied++
        }
        return LirihResult.Ok(applied)
    }

    /** Full sync cycle: device log first, then push pending ops, then pull & verify remote ops. */
    public fun syncAll(nowMs: Long): LirihResult<Int> {
        when (val res = syncDeviceLog()) {
            is LirihResult.Err -> return res
            is LirihResult.Ok -> Unit
        }
        when (val res = pushPendingOps()) {
            is LirihResult.Err -> return res
            is LirihResult.Ok -> Unit
        }
        return pullAndVerifyOps(nowMs)
    }

    /** Helper for an active, non-probation device to revoke [targetDeviceId] and rotate to epoch + 1. */
    public fun revokeDevice(
        targetDeviceId: Uuid16,
        nowMs: Long,
    ): LirihResult<SignedDeviceLogEntry> {
        val newEpoch = deviceLogState.currentEpoch + 1L
        val newVaultKey = random.nextBytes(SodiumCrypto.KEY_BYTES)
        val remaining =
            deviceLogState.devices.values.filter {
                it.status != DeviceStatus.REVOKED && it.deviceId != targetDeviceId
            }
        val wrapped = ArrayList<id.biz.litexly.lirih.core.devicelog.WrappedEpochKey>(remaining.size)
        for (dev in remaining) {
            val w =
                when (
                    val res =
                        DeviceLog.wrapVaultKeyForDevice(
                            sodium = sodium,
                            random = random,
                            vaultId = vaultId,
                            newEpoch = newEpoch,
                            actorDeviceId = selfDeviceId,
                            actorKexSk32 = selfKexKeypair.secretKey,
                            recipientDeviceId = dev.deviceId,
                            recipientKexPub32 = dev.kexPub32,
                            newVaultKey32 = newVaultKey,
                        )
                ) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            wrapped.add(w)
        }
        val entry =
            when (
                val res =
                    DeviceLog.encodeAndSign(
                        sodium = sodium,
                        vaultId = vaultId,
                        idx = deviceLogState.headIdx + 1L,
                        prevHash32 = deviceLogState.headHash32,
                        timestampMs = nowMs,
                        actorDeviceId = selfDeviceId,
                        payload = DeviceLogPayload.RevokeDevice(targetDeviceId, newEpoch, wrapped),
                        signingSecretKey64 = selfSignKeypair.secretKey,
                    )
            ) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val nextState =
            when (val res = DeviceLog.verifyNextEntry(sodium, vaultId, deviceLogState, entry)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        when (val res = transport.appendDeviceLog(vaultId, entry)) {
            is LirihResult.Err -> return res
            is LirihResult.Ok -> Unit
        }
        deviceLogState = nextState
        vaultKeysByEpoch[newEpoch] = newVaultKey
        return LirihResult.Ok(entry)
    }
}
