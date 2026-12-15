package id.biz.litexly.lirih.core.auth

import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * Challenge-response device authentication (`spec/protocol.md` §9).
 *
 * Devices sign the canonical transcript with their Ed25519 identity key to
 * obtain a short-lived device-scoped JWT.
 */
public data class AuthChallenge(
    public val vaultId: Uuid16,
    public val deviceId: Uuid16,
    public val challengeId: Uuid16,
    public val nonce32: ByteArray,
    public val issuedAtMs: Long,
    public val expiresAtMs: Long,
) {
    public fun canonicalTranscript(): LirihResult<ByteArray> {
        if (nonce32.size != NONCE_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Challenge nonce must be 32 bytes"))
        }
        val body = BinaryWriter(Uuid16.SIZE * 3 + NONCE_BYTES + 16)
        body.writeUuid(vaultId)
        body.writeUuid(deviceId)
        body.writeUuid(challengeId)
        body.writeBytes(nonce32)
        body.writeU64(issuedAtMs)
        body.writeU64(expiresAtMs)
        return LirihResult.Ok(DomainCrypto.domainInput(DomainCrypto.LABEL_AUTH_CHALLENGE, body.toByteArray()))
    }

    public fun sign(
        sodium: SodiumCrypto,
        deviceSignSecretKey64: ByteArray,
    ): LirihResult<ByteArray> =
        when (val t = canonicalTranscript()) {
            is LirihResult.Err -> t
            is LirihResult.Ok -> sodium.ed25519SignDetached(deviceSignSecretKey64, t.value)
        }

    public fun verify(
        sodium: SodiumCrypto,
        deviceSignPublicKey32: ByteArray,
        signature64: ByteArray,
        nowMs: Long,
    ): LirihResult<Unit> {
        if (nowMs > expiresAtMs) {
            return LirihResult.Err(LirihError.ExpiredChallenge("Auth challenge expired"))
        }
        val transcript =
            when (val t = canonicalTranscript()) {
                is LirihResult.Err -> return t
                is LirihResult.Ok -> t.value
            }
        if (!sodium.ed25519VerifyDetached(deviceSignPublicKey32, transcript, signature64)) {
            return LirihResult.Err(LirihError.TamperDetected("Invalid auth challenge signature"))
        }
        return LirihResult.Ok(Unit)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AuthChallenge) return false
        return vaultId == other.vaultId &&
            deviceId == other.deviceId &&
            challengeId == other.challengeId &&
            nonce32.contentEquals(other.nonce32) &&
            issuedAtMs == other.issuedAtMs &&
            expiresAtMs == other.expiresAtMs
    }

    override fun hashCode(): Int {
        var r = vaultId.hashCode()
        r = 31 * r + deviceId.hashCode()
        r = 31 * r + challengeId.hashCode()
        r = 31 * r + nonce32.contentHashCode()
        r = 31 * r + issuedAtMs.hashCode()
        r = 31 * r + expiresAtMs.hashCode()
        return r
    }

    public companion object {
        public const val NONCE_BYTES: Int = 32
    }
}
