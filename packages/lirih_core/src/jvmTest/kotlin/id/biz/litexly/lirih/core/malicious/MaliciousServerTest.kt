package id.biz.litexly.lirih.core.malicious

import id.biz.litexly.lirih.core.attachments.AttachmentCodec
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.Ed25519Keypair
import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SecretStreamEncrypted
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.crypto.X25519Keypair
import id.biz.litexly.lirih.core.devicelog.DeviceLog
import id.biz.litexly.lirih.core.devicelog.DeviceLogPayload
import id.biz.litexly.lirih.core.devicelog.SignedDeviceLogEntry
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.ops.OpCrypto
import id.biz.litexly.lirih.core.ops.OpHeader
import id.biz.litexly.lirih.core.ops.OpKind
import id.biz.litexly.lirih.core.ops.SignedOp
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol
import id.biz.litexly.lirih.core.sync.SyncEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Malicious-server test suite (§9): proves `SyncEngine` and `AttachmentCodec`
 * detect every server attack and surface the exact typed [LirihError].
 */
class MaliciousServerTest {
    private val sodium: SodiumCrypto = JvmSodiumCrypto()

    private class SeqRng(
        private var s: Long = 1001L,
    ) : RandomSource {
        override fun nextBytes(length: Int): ByteArray =
            ByteArray(length) {
                s = s * 6364136223846793005L + 1442695040888963407L
                ((s ushr 32) and 0xFFL).toByte()
            }
    }

    private fun <T> ok(res: LirihResult<T>): T = assertIs<LirihResult.Ok<T>>(res).value

    private data class TwoDeviceFixture(
        val server: ControllableFakeServer,
        val rng: SeqRng,
        val vaultId: Uuid16,
        val vaultKey1: ByteArray,
        val devA: Uuid16,
        val aSign: Ed25519Keypair,
        val aKex: X25519Keypair,
        val devB: Uuid16,
        val bSign: Ed25519Keypair,
        val bKex: X25519Keypair,
        val engineA: SyncEngine,
        val engineB: SyncEngine,
        val t0: Long,
    )

    private fun setupTwoDevices(): TwoDeviceFixture {
        val rng = SeqRng()
        val server = ControllableFakeServer()
        val vaultId = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val devA = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val devB = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val vaultKey1 = rng.nextBytes(32)
        val recKey = rng.nextBytes(32)
        val recKp = ok(RecoveryProtocol.deriveRecoverySigningKeypair(sodium, recKey, vaultId))

        val aSign = ok(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
        val aKexSk = rng.nextBytes(32)
        val aKex = X25519Keypair(ok(sodium.x25519PublicKeyFromSecret(aKexSk)), aKexSk)

        val bSign = ok(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
        val bKexSk = rng.nextBytes(32)
        val bKex = X25519Keypair(ok(sodium.x25519PublicKeyFromSecret(bKexSk)), bKexSk)

        val t0 = 1_700_000_000_000L
        val e0 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    0L,
                    ByteArray(32),
                    t0,
                    devA,
                    DeviceLogPayload.Genesis(devA, aSign.publicKey, aKex.publicKey, recKp.publicKey, 1, 1, ByteArray(8)),
                    aSign.secretKey,
                ),
            )
        val h0 = ok(e0.computeEntryHash(sodium))
        val ackB = ok(DeviceLog.computeDeviceAckDigest(sodium, vaultId, 1L, devB, bSign.publicKey, bKex.publicKey))
        val ackSigB = ok(sodium.ed25519SignDetached(bSign.secretKey, ackB))
        val e1 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    1L,
                    h0,
                    t0 + 1_000L,
                    devA,
                    DeviceLogPayload.AddDevice(
                        devB,
                        bSign.publicKey,
                        bKex.publicKey,
                        t0 + 1_000L + DeviceLog.PROBATION_DURATION_MS,
                        1,
                        1,
                        ackSigB,
                        ByteArray(8),
                    ),
                    aSign.secretKey,
                ),
            )
        server.appendDeviceLog(vaultId, e0)
        server.appendDeviceLog(vaultId, e1)

        val state = ok(DeviceLog.verifyLog(sodium, vaultId, listOf(e0, e1)))
        val engineA = SyncEngine(sodium, rng, server, vaultId, devA, aSign, aKex, state, mapOf(1L to vaultKey1), t0)
        val engineB = SyncEngine(sodium, rng, server, vaultId, devB, bSign, bKex, state, mapOf(1L to vaultKey1), t0)
        return TwoDeviceFixture(server, rng, vaultId, vaultKey1, devA, aSign, aKex, devB, bSign, bKex, engineA, engineB, t0)
    }

    @Test
    fun detectsReorderedOps() {
        val f = setupTwoDevices()
        ok(f.engineA.createLocalNoteUpsert("n1", "t1", "b1", f.t0 + 10_000L))
        ok(f.engineA.createLocalNoteUpsert("n2", "t2", "b2", f.t0 + 11_000L))
        ok(f.engineA.pushPendingOps())

        f.server.opsInterceptor = { ops -> ops.reversed() }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 12_000L)).error
        assertIs<LirihError.SequenceGapDetected>(err)
    }

    @Test
    fun detectsDroppedOpMidChain() {
        val f = setupTwoDevices()
        ok(f.engineA.createLocalNoteUpsert("n1", "t1", "b1", f.t0 + 10_000L))
        ok(f.engineA.createLocalNoteUpsert("n2", "t2", "b2", f.t0 + 11_000L))
        ok(f.engineA.createLocalNoteUpsert("n3", "t3", "b3", f.t0 + 12_000L))
        ok(f.engineA.pushPendingOps())

        // Server drops seq 2, serves seq 1 and seq 3
        f.server.opsInterceptor = { ops -> listOf(ops[0], ops[2]) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 13_000L)).error
        assertIs<LirihError.SequenceGapDetected>(err)
    }

    @Test
    fun detectsReplayedAndRolledBackOp() {
        val f = setupTwoDevices()
        val op1 = ok(f.engineA.createLocalNoteUpsert("n1", "t1", "b1", f.t0 + 10_000L))
        ok(f.engineA.createLocalNoteUpsert("n1", "t1", "b2", f.t0 + 11_000L))
        ok(f.engineA.pushPendingOps())
        ok(f.engineB.pullAndVerifyOps(f.t0 + 12_000L))

        // Server replays seq 1 again
        f.server.opsInterceptor = { listOf(op1) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 13_000L)).error
        assertIs<LirihError.RollbackOrReplayDetected>(err)
    }

    @Test
    fun detectsForkedDeviceChain() {
        val f = setupTwoDevices()
        val op1Real = ok(f.engineA.createLocalNoteUpsert("n1", "real", "body", f.t0 + 10_000L))
        ok(f.engineA.pushPendingOps())
        ok(f.engineB.pullAndVerifyOps(f.t0 + 11_000L))

        // Same device signs a conflicting op at seq 1 (fork)
        val hFork = OpHeader(1, 1, f.vaultId, f.devA, 1L, ByteArray(32), 1L, OpKind.NOTE_UPSERT)
        val op1Fork =
            ok(OpCrypto.seal(sodium, f.rng, hFork, """{"schema":1,"noteId":"n1"}""".encodeToByteArray(), f.vaultKey1, f.aSign.secretKey))
        f.server.opsInterceptor = { listOf(op1Fork) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 12_000L)).error
        assertIs<LirihError.ForkDetected>(err)
        assertEquals(
            1,
            f.engineB.noteStore
                .activeNotes()
                .size,
        )
        assertEquals(
            "real",
            f.engineB.noteStore
                .activeNotes()["n1"]
                ?.title,
        )
        assertIs<SignedOp>(op1Real)
    }

    @Test
    fun detectsInjectedRogueDeviceInDeviceLog() {
        val f = setupTwoDevices()
        val rogueId = ok(Uuid16.fromBytes(f.rng.nextBytes(16)))
        val rogueSign = ok(sodium.ed25519KeypairFromSeed(f.rng.nextBytes(32)))
        val rogueKexPk = ok(sodium.x25519PublicKeyFromSecret(f.rng.nextBytes(32)))
        val ackRogue = ok(DeviceLog.computeDeviceAckDigest(sodium, f.vaultId, 2L, rogueId, rogueSign.publicKey, rogueKexPk))
        val ackSigRogue = ok(sodium.ed25519SignDetached(rogueSign.secretKey, ackRogue))

        // Server injects add_device signed by rogue's own key while claiming actor = devA
        val forgedEntry =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    f.vaultId,
                    2L,
                    f.engineB.deviceLogState.headHash32,
                    f.t0 + 20_000L,
                    f.devA,
                    DeviceLogPayload.AddDevice(
                        rogueId,
                        rogueSign.publicKey,
                        rogueKexPk,
                        f.t0 + 20_000L + DeviceLog.PROBATION_DURATION_MS,
                        1,
                        1,
                        ackSigRogue,
                        ByteArray(8),
                    ),
                    rogueSign.secretKey, // WRONG signer!
                ),
            )
        f.server.appendDeviceLog(f.vaultId, forgedEntry)
        val err = assertIs<LirihResult.Err>(f.engineB.syncDeviceLog()).error
        assertIs<LirihError.TamperDetected>(err)
    }

    @Test
    fun detectsOpFromUnknownDevice() {
        val f = setupTwoDevices()
        val spyId = ok(Uuid16.fromBytes(f.rng.nextBytes(16)))
        val spySign = ok(sodium.ed25519KeypairFromSeed(f.rng.nextBytes(32)))
        val hSpy = OpHeader(1, 1, f.vaultId, spyId, 1L, ByteArray(32), 1L, OpKind.NOTE_UPSERT)
        val opSpy = ok(OpCrypto.seal(sodium, f.rng, hSpy, "spy".encodeToByteArray(), f.vaultKey1, spySign.secretKey))

        f.server.opsInterceptor = { listOf(opSpy) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 10_000L)).error
        assertIs<LirihError.UnknownDevice>(err)
    }

    @Test
    fun detectsCrossVaultSplice() {
        val f = setupTwoDevices()
        val otherVault = ok(Uuid16.fromBytes(f.rng.nextBytes(16)))
        val hOther = OpHeader(1, 1, otherVault, f.devA, 1L, ByteArray(32), 1L, OpKind.NOTE_UPSERT)
        val opOther = ok(OpCrypto.seal(sodium, f.rng, hOther, "other".encodeToByteArray(), f.vaultKey1, f.aSign.secretKey))

        f.server.opsInterceptor = { listOf(opOther) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 10_000L)).error
        assertIs<LirihError.CrossVaultSplice>(err)
    }

    @Test
    fun detectsCrossEpochSplice() {
        val f = setupTwoDevices()
        val hWrongEpoch = OpHeader(1, 1, f.vaultId, f.devA, 1L, ByteArray(32), 9L, OpKind.NOTE_UPSERT)
        val opWrongEpoch = ok(OpCrypto.seal(sodium, f.rng, hWrongEpoch, "bad-epoch".encodeToByteArray(), f.vaultKey1, f.aSign.secretKey))

        f.server.opsInterceptor = { listOf(opWrongEpoch) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 10_000L)).error
        assertIs<LirihError.EpochMismatch>(err)
    }

    @Test
    fun detectsStaleDeviceLog() {
        val f = setupTwoDevices()
        // Server strips entry 1 and serves only genesis (idx 0 < client's verified idx 1)
        f.server.deviceLogInterceptor = { entries -> listOf<SignedDeviceLogEntry>(entries.first()) }
        val err = assertIs<LirihResult.Err>(f.engineB.syncDeviceLog()).error
        assertIs<LirihError.RollbackOrReplayDetected>(err)
    }

    @Test
    fun detectsRevokedDeviceOpsServedAfterRevoke() {
        val f = setupTwoDevices()
        // Device B creates an op while still thinking it is active
        val opFromB = ok(f.engineB.createLocalNoteUpsert("n-revoked", "sneaky", "body", f.t0 + 10_000L))

        // Device A revokes B
        ok(f.engineA.revokeDevice(f.devB, f.t0 + 15_000L))

        // Malicious server still serves B's op to A
        f.server.opsInterceptor = { listOf(opFromB) }
        val err = assertIs<LirihResult.Err>(f.engineA.pullAndVerifyOps(f.t0 + 20_000L)).error
        assertIs<LirihError.RevokedDevice>(err)
    }

    @Test
    fun detectsTamperedHeaderAndTamperedCiphertext() {
        val f = setupTwoDevices()
        val op = ok(f.engineA.createLocalNoteUpsert("n1", "t", "b", f.t0 + 10_000L))

        // Tamper header (flip kind from 1 to 2)
        val badHeader = op.headerBytes.copyOf().also { it[80] = 2 }
        f.server.opsInterceptor = { listOf(SignedOp(badHeader, op.nonce, op.body, op.signature)) }
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 11_000L)).error,
        )

        // Tamper ciphertext byte
        val badBody = op.body.copyOf().also { it[10] = (it[10].toInt() xor 0xFF).toByte() }
        f.server.opsInterceptor = { listOf(SignedOp(op.headerBytes, op.nonce, badBody, op.signature)) }
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 11_000L)).error,
        )
    }

    @Test
    fun detectsTruncatedReorderedDuplicatedAndTrailingAttachmentChunks() {
        val fileKey = ByteArray(32) { (it + 5).toByte() }
        // 150 KiB -> 256 KiB bucket -> 4 chunks of 64 KiB
        val data = ByteArray(150_000) { (it % 251).toByte() }
        val enc = ok(AttachmentCodec.encrypt(sodium, fileKey, data))
        assertEquals(4, enc.chunks.size)

        // Truncated (drop final chunk)
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(
                AttachmentCodec.decrypt(sodium, fileKey, SecretStreamEncrypted(enc.header, enc.chunks.dropLast(1))),
            ).error,
        )
        // Reordered
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(
                AttachmentCodec.decrypt(
                    sodium,
                    fileKey,
                    SecretStreamEncrypted(enc.header, listOf(enc.chunks[1], enc.chunks[0], enc.chunks[2], enc.chunks[3])),
                ),
            ).error,
        )
        // Duplicated
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(
                AttachmentCodec.decrypt(
                    sodium,
                    fileKey,
                    SecretStreamEncrypted(enc.header, listOf(enc.chunks[0], enc.chunks[0], enc.chunks[2], enc.chunks[3])),
                ),
            ).error,
        )
        // Trailing chunk appended after TAG_FINAL
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(
                AttachmentCodec.decrypt(
                    sodium,
                    fileKey,
                    SecretStreamEncrypted(enc.header, enc.chunks + listOf(enc.chunks[0])),
                ),
            ).error,
        )
    }

    @Test
    fun storesUnknownFutureVersionWithoutTreatingAsAttack() {
        val f = setupTwoDevices()
        val op = ok(f.engineA.createLocalNoteUpsert("n1", "t", "b", f.t0 + 10_000L))
        val futureHeader = op.headerBytes.copyOf().also { it[1] = 2 } // v = 2
        val futureOp = SignedOp(futureHeader, op.nonce, op.body, op.signature)

        f.server.opsInterceptor = { listOf(futureOp) }
        val err = assertIs<LirihResult.Err>(f.engineB.pullAndVerifyOps(f.t0 + 11_000L)).error
        assertIs<LirihError.UnsupportedVersion>(err)
        assertEquals(1, f.engineB.unsupportedOps().size)
    }
}
