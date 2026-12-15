package id.biz.litexly.lirih.core.vectors

import id.biz.litexly.lirih.core.auth.AuthChallenge
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.codec.hexToBytes
import id.biz.litexly.lirih.core.codec.toHexString
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.devicelog.DeviceLog
import id.biz.litexly.lirih.core.devicelog.SignedDeviceLogEntry
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.hlc.HlcTimestamp
import id.biz.litexly.lirih.core.ops.DeviceChainExpectation
import id.biz.litexly.lirih.core.ops.OpCrypto
import id.biz.litexly.lirih.core.ops.SignedOp
import id.biz.litexly.lirih.core.pairing.PairingProtocol
import id.biz.litexly.lirih.core.pairing.PairingQrPayload
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Consumes every frozen golden vector under `spec/test-vectors/v1/` (I-19).
 *
 * CI MUST keep this suite passing forever across all future protocol versions.
 */
class GoldenVectorsV1Test {
    private val sodium: SodiumCrypto = JvmSodiumCrypto()
    private val json = Json { ignoreUnknownKeys = false }

    private fun vectorDir(): File {
        // Gradle runs jvmTest with working directory = packages/lirih_core
        val candidates =
            listOf(
                File("../../spec/test-vectors/v1"),
                File("spec/test-vectors/v1"),
            )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate spec/test-vectors/v1 from ${File(".").absolutePath}")
    }

    private fun loadJson(name: String): JsonObject = json.parseToJsonElement(File(vectorDir(), name).readText()).jsonObject

    private fun hex(s: String): ByteArray = assertIs<LirihResult.Ok<ByteArray>>(s.hexToBytes()).value

    private fun uuid(s: String): Uuid16 = assertIs<LirihResult.Ok<Uuid16>>(Uuid16.fromHex(s)).value

    private fun <T> ok(res: LirihResult<T>): T = assertIs<LirihResult.Ok<T>>(res).value

    @Test
    fun verifiesOpHeaderAndCryptoVectors() {
        val doc = loadJson("op_header_and_crypto.json")
        val vaultId = uuid(doc.getValue("vaultIdHex").jsonPrimitive.content)
        val vaultKey = hex(doc.getValue("vaultKeyHex").jsonPrimitive.content)
        val signPub = hex(doc.getValue("deviceSignPubHex").jsonPrimitive.content)

        var lastSeq = 0L
        var lastHash: ByteArray? = null
        for (item in doc.getValue("ops").jsonArray) {
            val o = item.jsonObject
            val op =
                SignedOp(
                    headerBytes = hex(o.getValue("headerHex").jsonPrimitive.content),
                    nonce = hex(o.getValue("nonceHex").jsonPrimitive.content),
                    body = hex(o.getValue("bodyHex").jsonPrimitive.content),
                    signature = hex(o.getValue("sigHex").jsonPrimitive.content),
                )
            val exp =
                DeviceChainExpectation(
                    vaultId = vaultId,
                    deviceSignPublicKey = signPub,
                    isRevoked = false,
                    lastSeq = lastSeq,
                    lastOpHash = lastHash,
                    lastEpoch = 1L,
                    vaultKeysByEpoch = mapOf(1L to vaultKey),
                )
            val verified = ok(OpCrypto.verifyAndOpen(sodium, op, exp))
            assertEquals(o.getValue("seq").jsonPrimitive.long, verified.header.seq)
            assertEquals(o.getValue("opHashHex").jsonPrimitive.content, verified.opHash.toHexString())
            assertContentEquals(hex(o.getValue("plaintextHex").jsonPrimitive.content), verified.plaintext)
            lastSeq = verified.header.seq
            lastHash = verified.opHash
        }
    }

    @Test
    fun verifiesDeviceLogVectors() {
        val doc = loadJson("device_log.json")
        val vaultId = uuid(doc.getValue("vaultIdHex").jsonPrimitive.content)
        val entries =
            doc.getValue("entries").jsonArray.map { el ->
                val o = el.jsonObject
                SignedDeviceLogEntry(
                    entryBytes = hex(o.getValue("entryHex").jsonPrimitive.content),
                    signature64 = hex(o.getValue("sigHex").jsonPrimitive.content),
                )
            }
        val state = ok(DeviceLog.verifyLog(sodium, vaultId, entries))
        assertEquals(4L, state.headIdx)
        assertEquals(3L, state.currentEpoch)
        val expectedHead =
            doc
                .getValue("entries")
                .jsonArray
                .last()
                .jsonObject
                .getValue("entryHashHex")
                .jsonPrimitive.content
        assertEquals(expectedHead, state.headHash32.toHexString())
    }

    @Test
    fun verifiesPairingAndSasVectors() {
        val doc = loadJson("pairing_and_sas.json")
        val relayId = uuid(doc.getValue("relayIdHex").jsonPrimitive.content)
        val expiresAt = doc.getValue("expiresAtMs").jsonPrimitive.long
        val qr = ok(PairingQrPayload.decode(hex(doc.getValue("qrPayloadHex").jsonPrimitive.content), expiresAt - 1L))
        assertEquals(relayId, qr.relayId)

        val sessA =
            ok(
                PairingProtocol.deriveSessionKey(
                    sodium,
                    hex(doc.getValue("aEphSkHex").jsonPrimitive.content),
                    hex(doc.getValue("bEphPubHex").jsonPrimitive.content),
                    relayId,
                    qr.pairingSecret16,
                    qr.trustedEphPublicKey32,
                    hex(doc.getValue("bEphPubHex").jsonPrimitive.content),
                ),
            )
        assertEquals(doc.getValue("sessionKeyHex").jsonPrimitive.content, sessA.toHexString())

        val sas =
            ok(
                PairingProtocol.deriveSasCode(
                    sodium,
                    sessA,
                    relayId,
                    qr.trustedEphPublicKey32,
                    hex(doc.getValue("bEphPubHex").jsonPrimitive.content),
                    hex(doc.getValue("bSignPubHex").jsonPrimitive.content),
                    hex(doc.getValue("bKexPubHex").jsonPrimitive.content),
                ),
            )
        assertEquals(doc.getValue("expectedSas").jsonPrimitive.content, sas)

        val pkg =
            ok(
                PairingProtocol.decryptProvisioning(
                    sodium,
                    sessA,
                    relayId,
                    hex(doc.getValue("provisioningCiphertextHex").jsonPrimitive.content),
                ),
            )
        assertEquals(1L, pkg.currentEpoch)
    }

    @Test
    fun verifiesAuthChallengeVectors() {
        val doc = loadJson("auth_challenge.json")
        val ch =
            AuthChallenge(
                vaultId = uuid(doc.getValue("vaultIdHex").jsonPrimitive.content),
                deviceId = uuid(doc.getValue("deviceIdHex").jsonPrimitive.content),
                challengeId = uuid(doc.getValue("challengeIdHex").jsonPrimitive.content),
                nonce32 = hex(doc.getValue("nonceHex").jsonPrimitive.content),
                issuedAtMs = doc.getValue("issuedAtMs").jsonPrimitive.long,
                expiresAtMs = doc.getValue("expiresAtMs").jsonPrimitive.long,
            )
        assertEquals(
            doc.getValue("canonicalTranscriptHex").jsonPrimitive.content,
            ok(ch.canonicalTranscript()).toHexString(),
        )
        ok(
            ch.verify(
                sodium,
                hex(doc.getValue("deviceSignPubHex").jsonPrimitive.content),
                hex(doc.getValue("signatureHex").jsonPrimitive.content),
                ch.issuedAtMs + 1_000L,
            ),
        )
    }

    @Test
    fun verifiesRecoveryHlcAndLukVectors() {
        val doc = loadJson("recovery_and_hlc.json")
        val vaultId = uuid(doc.getValue("vaultIdHex").jsonPrimitive.content)
        val recKey = hex(doc.getValue("recoveryKeyHex").jsonPrimitive.content)
        val words = doc.getValue("mnemonicWords").jsonArray.map { it.jsonPrimitive.content }
        assertContentEquals(recKey, ok(RecoveryProtocol.mnemonicToEntropy(sodium, words)))
        assertEquals(
            doc.getValue("recoveryEncKeyHex").jsonPrimitive.content,
            ok(RecoveryProtocol.deriveRecoveryEncKey(sodium, recKey, vaultId)).toHexString(),
        )
        assertEquals(
            doc.getValue("recoverySignPubHex").jsonPrimitive.content,
            ok(RecoveryProtocol.deriveRecoverySigningKeypair(sodium, recKey, vaultId)).publicKey.toHexString(),
        )
        val opened =
            ok(RecoveryProtocol.decryptRecoveryBlob(sodium, vaultId, recKey, hex(doc.getValue("recoveryBlobHex").jsonPrimitive.content)))
        assertEquals(1L, opened.epoch)

        val hlc = ok(HlcTimestamp.decode(hex(doc.getValue("hlcWireHex").jsonPrimitive.content)))
        assertEquals(doc.getValue("hlcPhysicalMs").jsonPrimitive.long, hlc.physicalMs)
        assertEquals(doc.getValue("hlcLogical").jsonPrimitive.long, hlc.logical)
        assertEquals(doc.getValue("hlcDeviceIdHex").jsonPrimitive.content, hlc.deviceId.toHex())

        val luk =
            ok(
                DomainCrypto.deriveLuk(
                    sodium,
                    hex(doc.getValue("lukDwkSecretHex").jsonPrimitive.content),
                    hex(doc.getValue("lukPinKeyHex").jsonPrimitive.content),
                ),
            )
        assertEquals(doc.getValue("lukHex").jsonPrimitive.content, luk.toHexString())
    }
}
