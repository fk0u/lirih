package id.biz.litexly.lirih.core.sync

import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.crypto.X25519Keypair
import id.biz.litexly.lirih.core.devicelog.DeviceLog
import id.biz.litexly.lirih.core.devicelog.DeviceLogPayload
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.malicious.ControllableFakeServer
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/**
 * Honest-server multi-device convergence scenarios (§10 Phase 2 acceptance):
 * 3 devices, offline concurrent edits, reconnect, tombstone delete, and revoke
 * with automatic epoch key unwrapping.
 */
class MultiDeviceSyncTest {
    private val sodium: SodiumCrypto = JvmSodiumCrypto()

    private class SeqRng(
        private var s: Long = 2026L,
    ) : RandomSource {
        override fun nextBytes(length: Int): ByteArray =
            ByteArray(length) {
                s = s * 6364136223846793005L + 1442695040888963407L
                ((s ushr 32) and 0xFFL).toByte()
            }
    }

    private fun <T> ok(res: LirihResult<T>): T = assertIs<LirihResult.Ok<T>>(res).value

    @Test
    fun threeDevicesOfflineEditsReconnectAndRevokeConverge() {
        val rng = SeqRng()
        val server = ControllableFakeServer()
        val vaultId = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val devA = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val devB = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val devC = ok(Uuid16.fromBytes(rng.nextBytes(16)))
        val vaultKey1 = rng.nextBytes(32)
        val recKp = ok(RecoveryProtocol.deriveRecoverySigningKeypair(sodium, rng.nextBytes(32), vaultId))

        val aSign = ok(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
        val aKexSk = rng.nextBytes(32)
        val aKex = X25519Keypair(ok(sodium.x25519PublicKeyFromSecret(aKexSk)), aKexSk)

        val bSign = ok(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
        val bKexSk = rng.nextBytes(32)
        val bKex = X25519Keypair(ok(sodium.x25519PublicKeyFromSecret(bKexSk)), bKexSk)

        val cSign = ok(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
        val cKexSk = rng.nextBytes(32)
        val cKex = X25519Keypair(ok(sodium.x25519PublicKeyFromSecret(cKexSk)), cKexSk)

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
                    DeviceLogPayload.Genesis(devA, aSign.publicKey, aKex.publicKey, recKp.publicKey, 1, 1, ByteArray(4)),
                    aSign.secretKey,
                ),
            )
        val h0 = ok(e0.computeEntryHash(sodium))

        val ackB = ok(DeviceLog.computeDeviceAckDigest(sodium, vaultId, 1L, devB, bSign.publicKey, bKex.publicKey))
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
                        ok(sodium.ed25519SignDetached(bSign.secretKey, ackB)),
                        ByteArray(4),
                    ),
                    aSign.secretKey,
                ),
            )
        val h1 = ok(e1.computeEntryHash(sodium))

        val ackC = ok(DeviceLog.computeDeviceAckDigest(sodium, vaultId, 2L, devC, cSign.publicKey, cKex.publicKey))
        val e2 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    2L,
                    h1,
                    t0 + 2_000L,
                    devA,
                    DeviceLogPayload.AddDevice(
                        devC,
                        cSign.publicKey,
                        cKex.publicKey,
                        t0 + 2_000L + DeviceLog.PROBATION_DURATION_MS,
                        1,
                        1,
                        ok(sodium.ed25519SignDetached(cSign.secretKey, ackC)),
                        ByteArray(4),
                    ),
                    aSign.secretKey,
                ),
            )
        server.appendDeviceLog(vaultId, e0)
        server.appendDeviceLog(vaultId, e1)
        server.appendDeviceLog(vaultId, e2)

        val initState = ok(DeviceLog.verifyLog(sodium, vaultId, listOf(e0, e1, e2)))
        val a = SyncEngine(sodium, rng, server, vaultId, devA, aSign, aKex, initState, mapOf(1L to vaultKey1), t0)
        val b = SyncEngine(sodium, rng, server, vaultId, devB, bSign, bKex, initState, mapOf(1L to vaultKey1), t0)
        val c = SyncEngine(sodium, rng, server, vaultId, devC, cSign, cKex, initState, mapOf(1L to vaultKey1), t0)

        // All 3 devices edit offline
        ok(a.createLocalNoteUpsert("shared", "Title A", "Body A", t0 + 10_000L))
        ok(b.createLocalNoteUpsert("shared", "Title B wins", null, t0 + 12_000L))
        ok(b.createLocalNoteUpsert("to-delete", "Temp", "Will be deleted", t0 + 12_500L))
        ok(c.createLocalNoteUpsert("from-c", "Note C", "Body C", t0 + 11_000L))
        ok(c.createLocalNoteDelete("to-delete", t0 + 15_000L))

        // Reconnect and sync all three
        ok(a.syncAll(t0 + 20_000L))
        ok(b.syncAll(t0 + 20_000L))
        ok(c.syncAll(t0 + 20_000L))
        ok(a.syncAll(t0 + 21_000L))
        ok(b.syncAll(t0 + 21_000L))

        // All 3 devices MUST converge to identical materialized note state
        assertEquals(a.noteStore.activeNotes(), b.noteStore.activeNotes())
        assertEquals(b.noteStore.activeNotes(), c.noteStore.activeNotes())
        assertEquals("Title B wins", a.noteStore.activeNotes()["shared"]?.title)
        assertEquals("Body A", a.noteStore.activeNotes()["shared"]?.body)
        assertFalse(a.noteStore.activeNotes().containsKey("to-delete"))
        assertEquals("Note C", a.noteStore.activeNotes()["from-c"]?.title)

        // Now A revokes C -> rotates to epoch 2
        ok(a.revokeDevice(devC, t0 + 30_000L))
        assertEquals(2L, a.deviceLogState.currentEpoch)

        // B syncs device log -> automatically unwraps epoch 2 key!
        ok(b.syncDeviceLog())
        assertEquals(2L, b.deviceLogState.currentEpoch)

        // A creates an epoch-2 note -> B pulls and decrypts it seamlessly
        ok(a.createLocalNoteUpsert("post-revoke", "Epoch 2", "Secret after C revoked", t0 + 35_000L))
        ok(a.pushPendingOps())
        ok(b.pullAndVerifyOps(t0 + 36_000L))
        assertEquals("Secret after C revoked", b.noteStore.activeNotes()["post-revoke"]?.body)

        // C cannot decrypt epoch-2 ops even if it pulls device log (C is revoked & has no epoch-2 key)
        ok(c.syncDeviceLog())
        assertIs<LirihError.EpochMismatch>(
            assertIs<LirihResult.Err>(c.pullAndVerifyOps(t0 + 37_000L)).error,
        )
    }
}
