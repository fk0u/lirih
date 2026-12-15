package id.biz.litexly.lirih.vectorgen

import id.biz.litexly.lirih.core.ProtocolConstants
import id.biz.litexly.lirih.core.auth.AuthChallenge
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.codec.toHexString
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.devicelog.DeviceLog
import id.biz.litexly.lirih.core.devicelog.DeviceLogPayload
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.hlc.HlcTimestamp
import id.biz.litexly.lirih.core.ops.OpCrypto
import id.biz.litexly.lirih.core.ops.OpHeader
import id.biz.litexly.lirih.core.ops.OpKind
import id.biz.litexly.lirih.core.pairing.PairingProtocol
import id.biz.litexly.lirih.core.pairing.PairingQrPayload
import id.biz.litexly.lirih.core.pairing.ProvisioningPackage
import id.biz.litexly.lirih.core.recovery.RecoveryPayload
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Deterministic golden test vector generator for Lirih `v1` (`spec/test-vectors/v1/`).
 *
 * Uses a test-only deterministic RNG seam (I-1) and is never linked into
 * production app builds.
 */
fun targetProtocolVersion(): Int = ProtocolConstants.PROTOCOL_VERSION

private class VectorRng(
    private var state: Long,
) : RandomSource {
    override fun nextBytes(length: Int): ByteArray =
        ByteArray(length) {
            state = state * 6364136223846793005L + 1442695040888963407L
            ((state ushr 32) and 0xFFL).toByte()
        }
}

private fun <T> unwrap(res: LirihResult<T>): T =
    when (res) {
        is LirihResult.Ok -> res.value
        is LirihResult.Err -> error("Unexpected vector generation error: ${res.error}")
    }

@Serializable
data class OpVectorFile(
    val version: Int,
    val suite: Int,
    val description: String,
    val vaultIdHex: String,
    val deviceIdHex: String,
    val vaultKeyHex: String,
    val deviceSignSeedHex: String,
    val deviceSignPubHex: String,
    val ops: List<OpVector>,
)

@Serializable
data class OpVector(
    val name: String,
    val seq: Long,
    val epoch: Long,
    val kind: Int,
    val prevHashHex: String,
    val itemKeyHex: String,
    val plaintextHex: String,
    val headerHex: String,
    val nonceHex: String,
    val bodyHex: String,
    val sigHex: String,
    val opHashHex: String,
)

@Serializable
data class DeviceLogVectorFile(
    val version: Int,
    val suite: Int,
    val description: String,
    val vaultIdHex: String,
    val recoveryKeyHex: String,
    val recoverySignPubHex: String,
    val entries: List<DeviceLogEntryVector>,
)

@Serializable
data class DeviceLogEntryVector(
    val name: String,
    val idx: Long,
    val entryHex: String,
    val sigHex: String,
    val entryHashHex: String,
)

@Serializable
data class PairingVectorFile(
    val version: Int,
    val description: String,
    val relayIdHex: String,
    val pairingSecretHex: String,
    val expiresAtMs: Long,
    val qrPayloadHex: String,
    val aEphSkHex: String,
    val aEphPubHex: String,
    val bEphSkHex: String,
    val bEphPubHex: String,
    val bSignPubHex: String,
    val bKexPubHex: String,
    val sessionKeyHex: String,
    val expectedSas: String,
    val provisioningCiphertextHex: String,
)

@Serializable
data class AuthChallengeVectorFile(
    val version: Int,
    val description: String,
    val vaultIdHex: String,
    val deviceIdHex: String,
    val challengeIdHex: String,
    val nonceHex: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val deviceSignPubHex: String,
    val canonicalTranscriptHex: String,
    val signatureHex: String,
)

@Serializable
data class RecoveryAndHlcVectorFile(
    val version: Int,
    val suite: Int,
    val description: String,
    val vaultIdHex: String,
    val recoveryKeyHex: String,
    val mnemonicWords: List<String>,
    val recoveryEncKeyHex: String,
    val recoverySignPubHex: String,
    val recoveryBlobHex: String,
    val hlcPhysicalMs: Long,
    val hlcLogical: Long,
    val hlcDeviceIdHex: String,
    val hlcWireHex: String,
    val lukDwkSecretHex: String,
    val lukPinKeyHex: String,
    val lukHex: String,
)

fun generateAllVectors(outputDir: File) {
    outputDir.mkdirs()
    val sodium: SodiumCrypto = JvmSodiumCrypto()
    val rng = VectorRng(20261215L)
    val json = Json { prettyPrint = true }

    val vaultId = unwrap(Uuid16.fromBytes(rng.nextBytes(16)))
    val devA = unwrap(Uuid16.fromBytes(rng.nextBytes(16)))
    val devB = unwrap(Uuid16.fromBytes(rng.nextBytes(16)))
    val devC = unwrap(Uuid16.fromBytes(rng.nextBytes(16)))

    val vaultKey1 = rng.nextBytes(32)
    val vaultKey2 = rng.nextBytes(32)
    val aSeed = rng.nextBytes(32)
    val aSign = unwrap(sodium.ed25519KeypairFromSeed(aSeed))
    val aKexSk = rng.nextBytes(32)
    val aKexPk = unwrap(sodium.x25519PublicKeyFromSecret(aKexSk))

    val bSign = unwrap(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
    val bKexSk = rng.nextBytes(32)
    val bKexPk = unwrap(sodium.x25519PublicKeyFromSecret(bKexSk))

    val cSign = unwrap(sodium.ed25519KeypairFromSeed(rng.nextBytes(32)))
    val cKexSk = rng.nextBytes(32)
    val cKexPk = unwrap(sodium.x25519PublicKeyFromSecret(cKexSk))

    // 1. Op vectors (seq 1 -> seq 2 chain)
    val pt1 = """{"schema":1,"id":"n1","body":"synthetic vector note 1"}""".encodeToByteArray()
    val opHeader1 = OpHeader(1, 1, vaultId, devA, 1L, ByteArray(32), 1L, OpKind.NOTE_UPSERT)
    val op1 = unwrap(OpCrypto.seal(sodium, rng, opHeader1, pt1, vaultKey1, aSign.secretKey))
    val op1Hash = unwrap(op1.computeOpHash(sodium))
    val itemKey1 = unwrap(OpCrypto.deriveItemKey(sodium, vaultKey1, vaultId, devA, 1L))

    val pt2 = """{"schema":1,"id":"n1","deleted":true}""".encodeToByteArray()
    val opHeader2 = OpHeader(1, 1, vaultId, devA, 2L, op1Hash, 1L, OpKind.NOTE_DELETE)
    val op2 = unwrap(OpCrypto.seal(sodium, rng, opHeader2, pt2, vaultKey1, aSign.secretKey))
    val op2Hash = unwrap(op2.computeOpHash(sodium))
    val itemKey2 = unwrap(OpCrypto.deriveItemKey(sodium, vaultKey1, vaultId, devA, 2L))

    val opFile =
        OpVectorFile(
            version = 1,
            suite = 1,
            description = "Lirih v1 op wire header, AEAD body, Ed25519 signature, and hash chain vectors",
            vaultIdHex = vaultId.toHex(),
            deviceIdHex = devA.toHex(),
            vaultKeyHex = vaultKey1.toHexString(),
            deviceSignSeedHex = aSeed.toHexString(),
            deviceSignPubHex = aSign.publicKey.toHexString(),
            ops =
                listOf(
                    OpVector(
                        name = "seq_1_note_upsert",
                        seq = 1L,
                        epoch = 1L,
                        kind = OpKind.NOTE_UPSERT.wireId,
                        prevHashHex = ByteArray(32).toHexString(),
                        itemKeyHex = itemKey1.toHexString(),
                        plaintextHex = pt1.toHexString(),
                        headerHex = op1.headerBytes.toHexString(),
                        nonceHex = op1.nonce.toHexString(),
                        bodyHex = op1.body.toHexString(),
                        sigHex = op1.signature.toHexString(),
                        opHashHex = op1Hash.toHexString(),
                    ),
                    OpVector(
                        name = "seq_2_note_delete",
                        seq = 2L,
                        epoch = 1L,
                        kind = OpKind.NOTE_DELETE.wireId,
                        prevHashHex = op1Hash.toHexString(),
                        itemKeyHex = itemKey2.toHexString(),
                        plaintextHex = pt2.toHexString(),
                        headerHex = op2.headerBytes.toHexString(),
                        nonceHex = op2.nonce.toHexString(),
                        bodyHex = op2.body.toHexString(),
                        sigHex = op2.signature.toHexString(),
                        opHashHex = op2Hash.toHexString(),
                    ),
                ),
        )
    File(outputDir, "op_header_and_crypto.json").writeText(json.encodeToString(opFile) + "\n")

    // 2. Device log vectors
    val recoveryKey = rng.nextBytes(32)
    val recKp = unwrap(RecoveryProtocol.deriveRecoverySigningKeypair(sodium, recoveryKey, vaultId))
    val t0 = 1_700_000_000_000L

    val e0 =
        unwrap(
            DeviceLog.encodeAndSign(
                sodium,
                vaultId,
                0L,
                ByteArray(32),
                t0,
                devA,
                DeviceLogPayload.Genesis(devA, aSign.publicKey, aKexPk, recKp.publicKey, 1, 1, rng.nextBytes(28)),
                aSign.secretKey,
            ),
        )
    val h0 = unwrap(e0.computeEntryHash(sodium))

    val ackB = unwrap(DeviceLog.computeDeviceAckDigest(sodium, vaultId, 1L, devB, bSign.publicKey, bKexPk))
    val ackSigB = unwrap(sodium.ed25519SignDetached(bSign.secretKey, ackB))
    val e1 =
        unwrap(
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
                    rng.nextBytes(28),
                ),
                aSign.secretKey,
            ),
        )
    val h1 = unwrap(e1.computeEntryHash(sodium))

    val e2 =
        unwrap(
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
    val h2 = unwrap(e2.computeEntryHash(sodium))

    val wrapA = unwrap(DeviceLog.wrapVaultKeyForDevice(sodium, rng, vaultId, 2L, devA, aKexSk, devA, aKexPk, vaultKey2))
    val e3 =
        unwrap(
            DeviceLog.encodeAndSign(
                sodium,
                vaultId,
                3L,
                h2,
                t0 + 5_000L,
                devA,
                DeviceLogPayload.RevokeDevice(devB, 2L, listOf(wrapA)),
                aSign.secretKey,
            ),
        )
    val h3 = unwrap(e3.computeEntryHash(sodium))

    val newRecKey = rng.nextBytes(32)
    val newRecKp = unwrap(RecoveryProtocol.deriveRecoverySigningKeypair(sodium, newRecKey, vaultId))
    val e4 =
        unwrap(
            DeviceLog.encodeAndSign(
                sodium,
                vaultId,
                4L,
                h3,
                t0 + 10_000L,
                Uuid16.ZERO,
                DeviceLogPayload.Recovery(devC, cSign.publicKey, cKexPk, 3L, newRecKp.publicKey, 1, 1, rng.nextBytes(28)),
                recKp.secretKey,
            ),
        )
    val h4 = unwrap(e4.computeEntryHash(sodium))

    val deviceLogFile =
        DeviceLogVectorFile(
            version = 1,
            suite = 1,
            description = "Lirih v1 device log chain: genesis, add_device, announce_versions, revoke_device, recovery",
            vaultIdHex = vaultId.toHex(),
            recoveryKeyHex = recoveryKey.toHexString(),
            recoverySignPubHex = recKp.publicKey.toHexString(),
            entries =
                listOf(
                    DeviceLogEntryVector("genesis", 0L, e0.entryBytes.toHexString(), e0.signature64.toHexString(), h0.toHexString()),
                    DeviceLogEntryVector("add_device", 1L, e1.entryBytes.toHexString(), e1.signature64.toHexString(), h1.toHexString()),
                    DeviceLogEntryVector(
                        "announce_versions",
                        2L,
                        e2.entryBytes.toHexString(),
                        e2.signature64.toHexString(),
                        h2.toHexString(),
                    ),
                    DeviceLogEntryVector("revoke_device", 3L, e3.entryBytes.toHexString(), e3.signature64.toHexString(), h3.toHexString()),
                    DeviceLogEntryVector("recovery", 4L, e4.entryBytes.toHexString(), e4.signature64.toHexString(), h4.toHexString()),
                ),
        )
    File(outputDir, "device_log.json").writeText(json.encodeToString(deviceLogFile) + "\n")

    // 3. Pairing & SAS vector
    val relayId = unwrap(Uuid16.fromBytes(rng.nextBytes(16)))
    val pairingSecret = rng.nextBytes(16)
    val aEphSk = rng.nextBytes(32)
    val aEphPk = unwrap(sodium.x25519PublicKeyFromSecret(aEphSk))
    val bEphSk = rng.nextBytes(32)
    val bEphPk = unwrap(sodium.x25519PublicKeyFromSecret(bEphSk))
    val qr = PairingQrPayload(1, relayId, aEphPk, pairingSecret, t0 + PairingQrPayload.TTL_MS)
    val sessionKey = unwrap(PairingProtocol.deriveSessionKey(sodium, aEphSk, bEphPk, relayId, pairingSecret, aEphPk, bEphPk))
    val sas = unwrap(PairingProtocol.deriveSasCode(sodium, sessionKey, relayId, aEphPk, bEphPk, bSign.publicKey, bKexPk))
    val pkg = ProvisioningPackage(vaultId, 1L, vaultKey1, 0L, h0)
    val encPkg = unwrap(PairingProtocol.encryptProvisioning(sodium, rng, sessionKey, relayId, pkg))

    val pairingFile =
        PairingVectorFile(
            version = 1,
            description = "Lirih v1 QR pairing payload, session key, 6-digit SAS, and provisioning package",
            relayIdHex = relayId.toHex(),
            pairingSecretHex = pairingSecret.toHexString(),
            expiresAtMs = qr.expiresAtMs,
            qrPayloadHex = qr.encode().toHexString(),
            aEphSkHex = aEphSk.toHexString(),
            aEphPubHex = aEphPk.toHexString(),
            bEphSkHex = bEphSk.toHexString(),
            bEphPubHex = bEphPk.toHexString(),
            bSignPubHex = bSign.publicKey.toHexString(),
            bKexPubHex = bKexPk.toHexString(),
            sessionKeyHex = sessionKey.toHexString(),
            expectedSas = sas,
            provisioningCiphertextHex = encPkg.toHexString(),
        )
    File(outputDir, "pairing_and_sas.json").writeText(json.encodeToString(pairingFile) + "\n")

    // 4. Auth challenge vector (consumed by both Kotlin and TypeScript server)
    val challengeId = unwrap(Uuid16.fromBytes(rng.nextBytes(16)))
    val challengeNonce = rng.nextBytes(32)
    val challenge = AuthChallenge(vaultId, devA, challengeId, challengeNonce, t0, t0 + 60_000L)
    val challengeTranscript = unwrap(challenge.canonicalTranscript())
    val challengeSig = unwrap(challenge.sign(sodium, aSign.secretKey))

    val authFile =
        AuthChallengeVectorFile(
            version = 1,
            description = "Lirih v1 Ed25519 auth challenge canonical transcript and signature",
            vaultIdHex = vaultId.toHex(),
            deviceIdHex = devA.toHex(),
            challengeIdHex = challengeId.toHex(),
            nonceHex = challengeNonce.toHexString(),
            issuedAtMs = challenge.issuedAtMs,
            expiresAtMs = challenge.expiresAtMs,
            deviceSignPubHex = aSign.publicKey.toHexString(),
            canonicalTranscriptHex = challengeTranscript.toHexString(),
            signatureHex = challengeSig.toHexString(),
        )
    File(outputDir, "auth_challenge.json").writeText(json.encodeToString(authFile) + "\n")

    // 5. Recovery blob, BIP39, HLC, and LUK vectors
    val mnemonic = unwrap(RecoveryProtocol.entropyToMnemonic(sodium, recoveryKey))
    val recEncKey = unwrap(RecoveryProtocol.deriveRecoveryEncKey(sodium, recoveryKey, vaultId))
    val recBlob =
        unwrap(
            RecoveryProtocol.encryptRecoveryBlob(
                sodium,
                rng,
                vaultId,
                recoveryKey,
                RecoveryPayload(1L, vaultKey1, 0L, h0),
            ),
        )
    val hlc = HlcTimestamp(t0 + 123_456L, 7L, devA)
    val dwkSecret = rng.nextBytes(32)
    val pinKey = rng.nextBytes(32)
    val luk = unwrap(DomainCrypto.deriveLuk(sodium, dwkSecret, pinKey))

    val recoveryHlcFile =
        RecoveryAndHlcVectorFile(
            version = 1,
            suite = 1,
            description = "Lirih v1 BIP39 recovery key, recovery blob, HLC wire encoding, and LUK derivation",
            vaultIdHex = vaultId.toHex(),
            recoveryKeyHex = recoveryKey.toHexString(),
            mnemonicWords = mnemonic,
            recoveryEncKeyHex = recEncKey.toHexString(),
            recoverySignPubHex = recKp.publicKey.toHexString(),
            recoveryBlobHex = recBlob.toHexString(),
            hlcPhysicalMs = hlc.physicalMs,
            hlcLogical = hlc.logical,
            hlcDeviceIdHex = devA.toHex(),
            hlcWireHex = hlc.encode().toHexString(),
            lukDwkSecretHex = dwkSecret.toHexString(),
            lukPinKeyHex = pinKey.toHexString(),
            lukHex = luk.toHexString(),
        )
    File(outputDir, "recovery_and_hlc.json").writeText(json.encodeToString(recoveryHlcFile) + "\n")
}

fun main(args: Array<String>) {
    val outDir = File(args.firstOrNull() ?: "spec/test-vectors/v1")
    generateAllVectors(outDir)
    println("Generated v1 golden vectors in ${outDir.absolutePath}")
}
