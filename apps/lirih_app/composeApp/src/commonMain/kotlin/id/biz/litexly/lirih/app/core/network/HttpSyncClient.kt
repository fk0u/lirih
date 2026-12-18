package id.biz.litexly.lirih.app.core.network

import id.biz.litexly.lirih.core.auth.AuthChallenge
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.codec.hexToBytes
import id.biz.litexly.lirih.core.codec.toHexString
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.devicelog.SignedDeviceLogEntry
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.ops.SignedOp
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class ChallengeReq(
    val vaultId: String,
    val deviceId: String,
)

@Serializable
private data class ChallengeResp(
    val challengeId: String,
    val nonceHex: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
)

@Serializable
private data class VerifyReq(
    val challengeId: String,
    val signatureHex: String,
)

@Serializable
private data class VerifyResp(
    val token: String,
    val expiresInSeconds: Int,
)

@Serializable
private data class OpDto(
    val headerHex: String,
    val nonceHex: String,
    val bodyHex: String,
    val sigHex: String,
)

@Serializable
private data class OpsResp(
    val ops: List<OpDto>,
)

@Serializable
private data class DeviceLogEntryDto(
    val idx: Long,
    val entryHex: String,
    val sigHex: String,
    val prevHashHex: String,
)

@Serializable
private data class DeviceLogResp(
    val entries: List<DeviceLogEntryDto>,
)

@Serializable
private data class RecoveryBlobReq(
    val blobHex: String,
)

/**
 * Real Ktor HTTP sync client talking to `lirih-server` (`server/src/app.ts`).
 *
 * Performs Ed25519 challenge-response auth (§6.4) and exchanges strictly
 * ciphertext ops, device log entries, and recovery blobs (I-6).
 */
class HttpSyncClient(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val sodium: SodiumCrypto,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val normalizedBase = baseUrl.trimEnd('/')
    private var bearerToken: String? = null

    suspend fun healthCheck(): Boolean =
        try {
            httpClient.get("$normalizedBase/healthz").status.isSuccess()
        } catch (_: Exception) {
            false
        }

    suspend fun authenticate(
        vaultIdUuid: String,
        deviceIdUuid: String,
        deviceSignSecretKey64: ByteArray,
    ): LirihResult<String> {
        val chResp =
            httpClient.post("$normalizedBase/v1/auth/challenge") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ChallengeReq(vaultIdUuid, deviceIdUuid)))
            }
        if (!chResp.status.isSuccess()) {
            return LirihResult.Err(LirihError.InvalidEncoding("Auth challenge failed: HTTP ${chResp.status.value}"))
        }
        val ch = json.decodeFromString<ChallengeResp>(chResp.bodyAsText())
        val vId =
            (Uuid16.fromHex(vaultIdUuid) as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("Invalid vaultId"))
        val dId =
            (Uuid16.fromHex(deviceIdUuid) as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("Invalid deviceId"))
        val cId =
            (Uuid16.fromHex(ch.challengeId) as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("Invalid challengeId"))
        val nonce =
            (ch.nonceHex.hexToBytes() as? LirihResult.Ok)?.value
                ?: return LirihResult.Err(LirihError.InvalidEncoding("Invalid challenge nonce"))

        val challenge = AuthChallenge(vId, dId, cId, nonce, ch.issuedAtMs, ch.expiresAtMs)
        val sig =
            when (val s = challenge.sign(sodium, deviceSignSecretKey64)) {
                is LirihResult.Ok -> s.value
                is LirihResult.Err -> return s
            }
        val verResp =
            httpClient.post("$normalizedBase/v1/auth/verify") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(VerifyReq(ch.challengeId, sig.toHexString())))
            }
        if (!verResp.status.isSuccess()) {
            return LirihResult.Err(LirihError.TamperDetected("Auth verify rejected: HTTP ${verResp.status.value}"))
        }
        val token = json.decodeFromString<VerifyResp>(verResp.bodyAsText()).token
        bearerToken = token
        return LirihResult.Ok(token)
    }

    suspend fun pushOp(
        vaultIdUuid: String,
        op: SignedOp,
    ): LirihResult<Unit> {
        val token = bearerToken ?: return LirihResult.Err(LirihError.InvalidEncoding("Not authenticated"))
        val dto =
            OpDto(
                headerHex = op.headerBytes.toHexString(),
                nonceHex = op.nonce.toHexString(),
                bodyHex = op.body.toHexString(),
                sigHex = op.signature.toHexString(),
            )
        val resp =
            httpClient.post("$normalizedBase/v1/vaults/$vaultIdUuid/ops") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(dto))
            }
        return when (resp.status.value) {
            201 -> LirihResult.Ok(Unit)
            409 -> LirihResult.Err(LirihError.SequenceGapDetected("Server rejected op seq conflict"))
            426 -> LirihResult.Err(LirihError.UnsupportedVersion(0, 1))
            else -> LirihResult.Err(LirihError.InvalidEncoding("Push op failed: HTTP ${resp.status.value}"))
        }
    }

    suspend fun fetchOps(vaultIdUuid: String): LirihResult<List<SignedOp>> {
        val token = bearerToken ?: return LirihResult.Err(LirihError.InvalidEncoding("Not authenticated"))
        val resp =
            httpClient.get("$normalizedBase/v1/vaults/$vaultIdUuid/ops") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        if (!resp.status.isSuccess()) {
            return LirihResult.Err(LirihError.InvalidEncoding("Fetch ops failed: HTTP ${resp.status.value}"))
        }
        val parsed = json.decodeFromString<OpsResp>(resp.bodyAsText())
        val out =
            parsed.ops.map { dto ->
                SignedOp(
                    headerBytes = (dto.headerHex.hexToBytes() as LirihResult.Ok).value,
                    nonce = (dto.nonceHex.hexToBytes() as LirihResult.Ok).value,
                    body = (dto.bodyHex.hexToBytes() as LirihResult.Ok).value,
                    signature = (dto.sigHex.hexToBytes() as LirihResult.Ok).value,
                )
            }
        return LirihResult.Ok(out)
    }

    suspend fun fetchDeviceLog(vaultIdUuid: String): LirihResult<List<SignedDeviceLogEntry>> {
        val token = bearerToken ?: return LirihResult.Err(LirihError.InvalidEncoding("Not authenticated"))
        val resp =
            httpClient.get("$normalizedBase/v1/vaults/$vaultIdUuid/device-log") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        if (!resp.status.isSuccess()) {
            return LirihResult.Err(LirihError.InvalidEncoding("Fetch device log failed: HTTP ${resp.status.value}"))
        }
        val parsed = json.decodeFromString<DeviceLogResp>(resp.bodyAsText())
        return LirihResult.Ok(
            parsed.entries.map { e ->
                SignedDeviceLogEntry(
                    entryBytes = (e.entryHex.hexToBytes() as LirihResult.Ok).value,
                    signature64 = (e.sigHex.hexToBytes() as LirihResult.Ok).value,
                )
            },
        )
    }

    suspend fun putRecoveryBlob(
        vaultIdUuid: String,
        blobBytes: ByteArray,
    ): LirihResult<Unit> {
        val token = bearerToken ?: return LirihResult.Err(LirihError.InvalidEncoding("Not authenticated"))
        val resp =
            httpClient.put("$normalizedBase/v1/vaults/$vaultIdUuid/recovery-blob") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(RecoveryBlobReq(blobBytes.toHexString())))
            }
        return if (resp.status.isSuccess()) {
            LirihResult.Ok(Unit)
        } else {
            LirihResult.Err(LirihError.InvalidEncoding("Put recovery blob failed: HTTP ${resp.status.value}"))
        }
    }
}
