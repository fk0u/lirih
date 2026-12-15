package id.biz.litexly.lirih.core

import id.biz.litexly.lirih.core.attachments.AttachmentCodec
import id.biz.litexly.lirih.core.auth.AuthChallenge
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.codec.hexToBytes
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.Ed25519Keypair
import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SecretStreamEncrypted
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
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
import id.biz.litexly.lirih.core.ops.VerifiedOp
import id.biz.litexly.lirih.core.pairing.PairingProtocol
import id.biz.litexly.lirih.core.pairing.PairingQrPayload
import id.biz.litexly.lirih.core.pairing.ProvisioningPackage
import id.biz.litexly.lirih.core.recovery.RecoveryPayload
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProtocolUnitTest {
    private val sodium: SodiumCrypto = JvmSodiumCrypto()

    /** Test-only deterministic RNG seam (I-1). Never shipped in production. */
    private class DeterministicRng(
        private var counter: Int = 1,
    ) : RandomSource {
        override fun nextBytes(length: Int): ByteArray = ByteArray(length) { idx -> ((counter++ * 31 + idx * 17) and 0xFF).toByte() }
    }

    private fun <T> ok(res: LirihResult<T>): T = assertIs<LirihResult.Ok<T>>(res).value

    private fun uuid(seed: Int): Uuid16 = ok(Uuid16.fromBytes(ByteArray(16) { (seed + it).toByte() }))

    @Test
    fun bip39KnownAnswerTestsAndRecoveryBlob() {
        // Official BIP39 256-bit KAT #1: all zeros
        val zeroEntropy = ByteArray(32)
        val zeroWords = ok(RecoveryProtocol.entropyToMnemonic(sodium, zeroEntropy))
        assertEquals(
            "abandon abandon abandon abandon abandon abandon abandon abandon " +
                "abandon abandon abandon abandon abandon abandon abandon abandon " +
                "abandon abandon abandon abandon abandon abandon abandon art",
            zeroWords.joinToString(" "),
        )
        assertContentEquals(zeroEntropy, ok(RecoveryProtocol.mnemonicToEntropy(sodium, zeroWords)))

        // Official BIP39 256-bit KAT #2: 0x7f repeated 32 times
        val sevenF = ok("7f".repeat(32).hexToBytes())
        val sevenFWords = ok(RecoveryProtocol.entropyToMnemonic(sodium, sevenF))
        assertEquals(
            "legal winner thank year wave sausage worth useful legal winner thank year " +
                "wave sausage worth useful legal winner thank year wave sausage worth title",
            sevenFWords.joinToString(" "),
        )
        assertContentEquals(sevenF, ok(RecoveryProtocol.mnemonicToEntropy(sodium, sevenFWords)))

        // Invalid checksum rejected
        val badChecksum = zeroWords.dropLast(1) + "abandon"
        assertIs<LirihError.InvalidMnemonic>(
            assertIs<LirihResult.Err>(RecoveryProtocol.mnemonicToEntropy(sodium, badChecksum)).error,
        )

        // Recovery blob round-trip + wrong key failure
        val vaultId = uuid(1)
        val recoveryKey = ByteArray(32) { (it + 7).toByte() }
        val payload = RecoveryPayload(2L, ByteArray(32) { 0x42 }, 5L, ByteArray(32) { 0x11 })
        val blob = ok(RecoveryProtocol.encryptRecoveryBlob(sodium, DeterministicRng(), vaultId, recoveryKey, payload))
        assertEquals(RecoveryProtocol.BLOB_WIRE_SIZE, blob.size)
        val opened = ok(RecoveryProtocol.decryptRecoveryBlob(sodium, vaultId, recoveryKey, blob))
        assertEquals(2L, opened.epoch)
        assertContentEquals(payload.vaultKey32, opened.vaultKey32)
        assertEquals(5L, opened.deviceLogIdx)
        assertContentEquals(payload.deviceLogHeadHash32, opened.deviceLogHeadHash32)

        val wrongKey = recoveryKey.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(RecoveryProtocol.decryptRecoveryBlob(sodium, vaultId, wrongKey, blob)).error,
        )
    }

    @Test
    fun opSealVerifyAndAllErrorBranches() {
        val rng = DeterministicRng()
        val vaultId = uuid(10)
        val deviceId = uuid(20)
        val vaultKey = ByteArray(32) { (it + 3).toByte() }
        val devKp = ok(sodium.ed25519KeypairFromSeed(ByteArray(32) { (it + 9).toByte() }))

        val h1 = OpHeader(1, 1, vaultId, deviceId, 1L, ByteArray(32), 1L, OpKind.NOTE_UPSERT)
        val pt1 = """{"schema":1,"body":"hello lirih"}""".encodeToByteArray()
        val op1 = ok(OpCrypto.seal(sodium, rng, h1, pt1, vaultKey, devKp.secretKey))

        val exp1 =
            DeviceChainExpectation(
                vaultId = vaultId,
                deviceSignPublicKey = devKp.publicKey,
                isRevoked = false,
                lastSeq = 0L,
                lastOpHash = null,
                lastEpoch = 1L,
                vaultKeysByEpoch = mapOf(1L to vaultKey),
            )
        val v1: VerifiedOp = ok(OpCrypto.verifyAndOpen(sodium, op1, exp1))
        assertContentEquals(pt1, v1.plaintext)
        assertEquals(h1, v1.header)

        // Future v=2 must return UnsupportedVersion (I-19), not TamperDetected
        val futureHeader = op1.headerBytes.copyOf().also { it[1] = 2 }
        val futureOp = SignedOp(futureHeader, op1.nonce, op1.body, op1.signature)
        assertIs<LirihError.UnsupportedVersion>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, futureOp, exp1)).error,
        )

        // Cross-vault splice
        assertIs<LirihError.CrossVaultSplice>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, op1, exp1.copy(vaultId = uuid(99)))).error,
        )

        // Revoked device
        assertIs<LirihError.RevokedDevice>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, op1, exp1.copy(isRevoked = true))).error,
        )

        // Tampered ciphertext
        val badBody = op1.body.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        assertIs<LirihError.TamperDetected>(
            assertIs<LirihResult.Err>(
                OpCrypto.verifyAndOpen(sodium, SignedOp(op1.headerBytes, op1.nonce, badBody, op1.signature), exp1),
            ).error,
        )

        // Sequence gap (seq 1 when lastSeq == 0 -> try seq 2 directly)
        val hGap = OpHeader(1, 1, vaultId, deviceId, 2L, v1.opHash, 1L, OpKind.NOTE_UPSERT)
        val opGap = ok(OpCrypto.seal(sodium, rng, hGap, pt1, vaultKey, devKp.secretKey))
        assertIs<LirihError.SequenceGapDetected>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, opGap, exp1)).error,
        )

        // Replay & Fork at seq 1 when lastSeq == 1
        val expAfter1 = exp1.copy(lastSeq = 1L, lastOpHash = v1.opHash)
        assertIs<LirihError.RollbackOrReplayDetected>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, op1, expAfter1, v1.opHash)).error,
        )
        val op1Fork = ok(OpCrypto.seal(sodium, rng, h1, "forked".encodeToByteArray(), vaultKey, devKp.secretKey))
        assertIs<LirihError.ForkDetected>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, op1Fork, expAfter1, v1.opHash)).error,
        )

        // Chain break (bad prev_hash at seq 2)
        val hBadPrev = OpHeader(1, 1, vaultId, deviceId, 2L, ByteArray(32) { 0x55 }, 1L, OpKind.NOTE_DELETE)
        val opBadPrev = ok(OpCrypto.seal(sodium, rng, hBadPrev, pt1, vaultKey, devKp.secretKey))
        assertIs<LirihError.ChainBreakDetected>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, opBadPrev, expAfter1)).error,
        )

        // Epoch mismatch
        val hBadEpoch = OpHeader(1, 1, vaultId, deviceId, 2L, v1.opHash, 99L, OpKind.NOTE_UPSERT)
        val opBadEpoch = ok(OpCrypto.seal(sodium, rng, hBadEpoch, pt1, vaultKey, devKp.secretKey))
        assertIs<LirihError.EpochMismatch>(
            assertIs<LirihResult.Err>(OpCrypto.verifyAndOpen(sodium, opBadEpoch, expAfter1)).error,
        )
    }

    @Test
    fun deviceLogLifecycleProbationRevokeAndRecovery() {
        val rng = DeterministicRng(50)
        val vaultId = uuid(100)
        val devA = uuid(101)
        val devB = uuid(102)
        val devC = uuid(103)

        val aSign = ok(sodium.ed25519KeypairFromSeed(ByteArray(32) { 1 }))
        val aKexSk = ByteArray(32) { 2 }
        val aKexPk = ok(sodium.x25519PublicKeyFromSecret(aKexSk))

        val bSign = ok(sodium.ed25519KeypairFromSeed(ByteArray(32) { 3 }))
        val bKexSk = ByteArray(32) { 4 }
        val bKexPk = ok(sodium.x25519PublicKeyFromSecret(bKexSk))

        val cSign = ok(sodium.ed25519KeypairFromSeed(ByteArray(32) { 5 }))
        val cKexSk = ByteArray(32) { 6 }
        val cKexPk = ok(sodium.x25519PublicKeyFromSecret(cKexSk))

        val recoveryKey = ByteArray(32) { 7 }
        val recKp: Ed25519Keypair = ok(RecoveryProtocol.deriveRecoverySigningKeypair(sodium, recoveryKey, vaultId))

        val t0 = 1_700_000_000_000L
        // 0: genesis
        val e0 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    0L,
                    ByteArray(32),
                    t0,
                    devA,
                    DeviceLogPayload.Genesis(devA, aSign.publicKey, aKexPk, recKp.publicKey, 1, 1, ByteArray(4)),
                    aSign.secretKey,
                ),
            )
        val h0 = ok(e0.computeEntryHash(sodium))

        // 1: add_device B (24h probation)
        val ackB = ok(DeviceLog.computeDeviceAckDigest(sodium, vaultId, 1L, devB, bSign.publicKey, bKexPk))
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
                        bKexPk,
                        t0 + 1_000L + DeviceLog.PROBATION_DURATION_MS,
                        1,
                        1,
                        ackSigB,
                        ByteArray(4),
                    ),
                    aSign.secretKey,
                ),
            )
        val h1 = ok(e1.computeEntryHash(sodium))

        // Verify probation violation: B tries to revoke A 1 hour after joining -> MUST fail (I-9)
        val vk2 = ByteArray(32) { 0x22 }
        val wrapForB = ok(DeviceLog.wrapVaultKeyForDevice(sodium, rng, vaultId, 2L, devB, bKexSk, devB, bKexPk, vk2))
        val badRevoke =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    2L,
                    h1,
                    t0 + 3_600_000L,
                    devB,
                    DeviceLogPayload.RevokeDevice(devA, 2L, listOf(wrapForB)),
                    bSign.secretKey,
                ),
            )
        val stateAfter1: VerifiedDeviceLogState = ok(DeviceLog.verifyLog(sodium, vaultId, listOf(e0, e1)))
        assertIs<LirihError.ProbationViolation>(
            assertIs<LirihResult.Err>(DeviceLog.verifyNextEntry(sodium, vaultId, stateAfter1, badRevoke)).error,
        )

        // 2: B announces versions during probation (allowed)
        val e2 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    2L,
                    h1,
                    t0 + 2_000L,
                    devB,
                    DeviceLogPayload.AnnounceVersions(1, 1),
                    bSign.secretKey,
                ),
            )
        val h2 = ok(e2.computeEntryHash(sodium))

        // 3: A revokes B and rotates to epoch 2 (wrapped only for A)
        val wrapForA = ok(DeviceLog.wrapVaultKeyForDevice(sodium, rng, vaultId, 2L, devA, aKexSk, devA, aKexPk, vk2))
        val unwrappedA = ok(DeviceLog.unwrapVaultKeyForDevice(sodium, vaultId, 2L, devA, aKexPk, devA, aKexSk, wrapForA))
        assertContentEquals(vk2, unwrappedA)

        val e3 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    3L,
                    h2,
                    t0 + 5_000L,
                    devA,
                    DeviceLogPayload.RevokeDevice(devB, 2L, listOf(wrapForA)),
                    aSign.secretKey,
                ),
            )
        val h3 = ok(e3.computeEntryHash(sodium))

        // 4: Full-loss recovery signed by Recovery Signing Key (ADR-0005), establishes devC at epoch 3
        val newRecPub = ByteArray(32) { 0x77 }
        val e4 =
            ok(
                DeviceLog.encodeAndSign(
                    sodium,
                    vaultId,
                    4L,
                    h3,
                    t0 + 10_000L,
                    Uuid16.ZERO,
                    DeviceLogPayload.Recovery(devC, cSign.publicKey, cKexPk, 3L, newRecPub, 1, 1, ByteArray(4)),
                    recKp.secretKey,
                ),
            )

        val finalState = ok(DeviceLog.verifyLog(sodium, vaultId, listOf<SignedDeviceLogEntry>(e0, e1, e2, e3, e4)))
        assertEquals(4L, finalState.headIdx)
        assertEquals(3L, finalState.currentEpoch)
        assertEquals(DeviceStatus.REVOKED, finalState.devices[devA]?.status)
        assertEquals(DeviceStatus.REVOKED, finalState.devices[devB]?.status)
        assertEquals(DeviceStatus.ACTIVE, finalState.devices[devC]?.status)
    }

    @Test
    fun pairingQrSasAuthChallengeAttachmentsAndHlc() {
        val rng = DeterministicRng(90)
        val vaultId = uuid(1)
        val devB = uuid(2)
        val relayId = uuid(3)
        val aEphSk = ByteArray(32) { 10 }
        val aEphPk = ok(sodium.x25519PublicKeyFromSecret(aEphSk))
        val bEphSk = ByteArray(32) { 20 }
        val bEphPk = ok(sodium.x25519PublicKeyFromSecret(bEphSk))
        val bSign = ok(sodium.ed25519KeypairFromSeed(ByteArray(32) { 30 }))
        val bKexPk = ok(sodium.x25519PublicKeyFromSecret(ByteArray(32) { 40 }))
        val secret = ByteArray(16) { 0x5A }

        val qr = PairingQrPayload(1, relayId, aEphPk, secret, 100_000L)
        val qrWire = qr.encode()
        assertEquals(PairingQrPayload.WIRE_SIZE, qrWire.size)
        assertEquals(qr, ok(PairingQrPayload.decode(qrWire, 50_000L)))
        assertIs<LirihError.ExpiredPairing>(
            assertIs<LirihResult.Err>(PairingQrPayload.decode(qrWire, 100_001L)).error,
        )

        val sessA = ok(PairingProtocol.deriveSessionKey(sodium, aEphSk, bEphPk, relayId, secret, aEphPk, bEphPk))
        val sessB = ok(PairingProtocol.deriveSessionKey(sodium, bEphSk, aEphPk, relayId, secret, aEphPk, bEphPk))
        assertContentEquals(sessA, sessB)

        val sasA = ok(PairingProtocol.deriveSasCode(sodium, sessA, relayId, aEphPk, bEphPk, bSign.publicKey, bKexPk))
        val sasB = ok(PairingProtocol.deriveSasCode(sodium, sessB, relayId, aEphPk, bEphPk, bSign.publicKey, bKexPk))
        assertEquals(sasA, sasB)
        assertEquals(6, sasA.length)
        assertTrue(sasA.all { it.isDigit() })

        val pkg = ProvisioningPackage(vaultId, 1L, ByteArray(32) { 0x33 }, 0L, ByteArray(32) { 0x44 })
        val encPkg = ok(PairingProtocol.encryptProvisioning(sodium, rng, sessA, relayId, pkg))
        val decPkg = ok(PairingProtocol.decryptProvisioning(sodium, sessB, relayId, encPkg))
        assertContentEquals(pkg.vaultKey32, decPkg.vaultKey32)

        // Auth challenge
        val ch = AuthChallenge(vaultId, devB, uuid(4), ByteArray(32) { 0x77 }, 1_000L, 61_000L)
        val chSig = ok(ch.sign(sodium, bSign.secretKey))
        ok(ch.verify(sodium, bSign.publicKey, chSig, 10_000L))
        assertIs<LirihError.ExpiredChallenge>(
            assertIs<LirihResult.Err>(ch.verify(sodium, bSign.publicKey, chSig, 61_001L)).error,
        )

        // Attachments
        val fileKey = ByteArray(32) { 0x66 }
        val photo = ByteArray(5_000) { (it % 251).toByte() }
        val encAtt: SecretStreamEncrypted = ok(AttachmentCodec.encrypt(sodium, fileKey, photo))
        assertContentEquals(photo, ok(AttachmentCodec.decrypt(sodium, fileKey, encAtt)))
        assertIs<LirihError.AttachmentTooLarge>(
            assertIs<LirihResult.Err>(AttachmentCodec.selectBucket(AttachmentCodec.MAX_PLAINTEXT_BYTES + 1)).error,
        )

        // HLC
        val hlc0 = HlcTimestamp(1_000L, 0L, uuid(1))
        val hlc1 = HlcTimestamp.tickLocal(hlc0, 1_000L, uuid(1))
        assertEquals(1L, hlc1.logical)
        assertTrue(hlc1 > hlc0)
        assertEquals(hlc1, ok(HlcTimestamp.decode(hlc1.encode())))
        val hlcRemote = HlcTimestamp(1_500L, 3L, uuid(2))
        val hlcMerged = ok(HlcTimestamp.receiveRemote(hlc1, hlcRemote, 1_200L, uuid(1)))
        assertEquals(1_500L, hlcMerged.physicalMs)
        assertEquals(4L, hlcMerged.logical)
        assertIs<LirihError.ClockDriftExceeded>(
            assertIs<LirihResult.Err>(
                HlcTimestamp.receiveRemote(hlc1, HlcTimestamp(100_000L, 0L, uuid(2)), 1_000L, uuid(1)),
            ).error,
        )

        // Domain LUK derivation smoke check
        val luk = ok(DomainCrypto.deriveLuk(sodium, ByteArray(32) { 1 }, ByteArray(32) { 2 }))
        assertEquals(32, luk.size)
    }
}
