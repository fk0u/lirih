package id.biz.litexly.lirih.core.pairing

import id.biz.litexly.lirih.core.ProtocolConstants
import id.biz.litexly.lirih.core.codec.BinaryReader
import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * 74-byte QR payload displayed by the already-trusted device A and scanned
 * by the new device B (`spec/protocol.md` §8.1, I-11, I-12).
 */
public class PairingQrPayload(
    public val v: Int,
    public val relayId: Uuid16,
    public val trustedEphPublicKey32: ByteArray,
    public val pairingSecret16: ByteArray,
    public val expiresAtMs: Long,
) {
    public fun encode(): ByteArray {
        require(trustedEphPublicKey32.size == SodiumCrypto.X25519_KEY_BYTES)
        require(pairingSecret16.size == PAIRING_SECRET_BYTES)
        val w = BinaryWriter(WIRE_SIZE)
        w.writeU16(v)
        w.writeUuid(relayId)
        w.writeBytes(trustedEphPublicKey32)
        w.writeBytes(pairingSecret16)
        w.writeU64(expiresAtMs)
        return w.toByteArray()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PairingQrPayload) return false
        return v == other.v &&
            relayId == other.relayId &&
            trustedEphPublicKey32.contentEquals(other.trustedEphPublicKey32) &&
            pairingSecret16.contentEquals(other.pairingSecret16) &&
            expiresAtMs == other.expiresAtMs
    }

    override fun hashCode(): Int {
        var r = v
        r = 31 * r + relayId.hashCode()
        r = 31 * r + trustedEphPublicKey32.contentHashCode()
        r = 31 * r + pairingSecret16.contentHashCode()
        r = 31 * r + expiresAtMs.hashCode()
        return r
    }

    override fun toString(): String = "PairingQrPayload(v=$v, redacted)"

    public companion object {
        public const val PAIRING_SECRET_BYTES: Int = 16
        public const val TTL_MS: Long = 90_000L
        public const val WIRE_SIZE: Int = 74

        public fun decode(
            bytes: ByteArray,
            nowMs: Long,
        ): LirihResult<PairingQrPayload> {
            if (bytes.size != WIRE_SIZE) {
                return LirihResult.Err(
                    LirihError.InvalidEncoding("Pairing QR payload must be $WIRE_SIZE bytes"),
                )
            }
            val r = BinaryReader(bytes)
            val v =
                (r.readU16() as? LirihResult.Ok)?.value ?: return LirihResult.Err(
                    LirihError.InvalidEncoding("Failed to read QR v"),
                )
            if (v > ProtocolConstants.PROTOCOL_VERSION) {
                return LirihResult.Err(LirihError.UnsupportedVersion(v, ProtocolConstants.CRYPTO_SUITE))
            }
            if (v == 0) {
                return LirihResult.Err(LirihError.InvalidEncoding("QR v must be >= 1"))
            }
            val relayId =
                when (val res = r.readUuid()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val aEphPub =
                when (val res = r.readBytes(SodiumCrypto.X25519_KEY_BYTES)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val secret =
                when (val res = r.readBytes(PAIRING_SECRET_BYTES)) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val expiresAt =
                when (val res = r.readU64()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            // I-12: 90 s expiry enforced strictly
            if (nowMs > expiresAt) {
                return LirihResult.Err(LirihError.ExpiredPairing("Pairing QR has expired"))
            }
            return LirihResult.Ok(PairingQrPayload(v, relayId, aEphPub, secret, expiresAt))
        }
    }
}

/** Provisioning secrets delivered from trusted device A to new device B after SAS confirmation. */
public class ProvisioningPackage(
    public val vaultId: Uuid16,
    public val currentEpoch: Long,
    public val vaultKey32: ByteArray,
    public val deviceLogIdx: Long,
    public val deviceLogHeadHash32: ByteArray,
) {
    public fun encode(): ByteArray {
        val w = BinaryWriter(WIRE_SIZE)
        w.writeUuid(vaultId)
        w.writeU32(currentEpoch)
        w.writeBytes(vaultKey32)
        w.writeU64(deviceLogIdx)
        w.writeBytes(deviceLogHeadHash32)
        return w.toByteArray()
    }

    override fun toString(): String = "ProvisioningPackage(epoch=$currentEpoch, redacted)"

    public companion object {
        public const val WIRE_SIZE: Int = 16 + 4 + 32 + 8 + 32

        public fun decode(bytes: ByteArray): LirihResult<ProvisioningPackage> {
            if (bytes.size != WIRE_SIZE) {
                return LirihResult.Err(LirihError.InvalidEncoding("Invalid provisioning package size"))
            }
            val r = BinaryReader(bytes)
            val vaultId = (r.readUuid() as LirihResult.Ok).value
            val epoch = (r.readU32() as LirihResult.Ok).value
            val vaultKey = (r.readBytes(SodiumCrypto.KEY_BYTES) as LirihResult.Ok).value
            val idx = (r.readU64() as LirihResult.Ok).value
            val headHash = (r.readBytes(SodiumCrypto.HASH_BYTES) as LirihResult.Ok).value
            return LirihResult.Ok(ProvisioningPackage(vaultId, epoch, vaultKey, idx, headHash))
        }
    }
}

/** Cryptographic primitives for QR device pairing (`spec/protocol.md` §8, I-11, I-12). */
public object PairingProtocol {
    public fun deriveSessionKey(
        sodium: SodiumCrypto,
        myEphSecretKey32: ByteArray,
        peerEphPublicKey32: ByteArray,
        relayId: Uuid16,
        pairingSecret16: ByteArray,
        trustedEphPublicKey32: ByteArray,
        newDeviceEphPublicKey32: ByteArray,
    ): LirihResult<ByteArray> {
        val ecdh =
            when (val res = sodium.x25519ScalarMult(myEphSecretKey32, peerEphPublicKey32)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        try {
            val ctx = BinaryWriter(16 + 16 + 32 + 32)
            ctx.writeUuid(relayId)
            ctx.writeBytes(pairingSecret16)
            ctx.writeBytes(trustedEphPublicKey32)
            ctx.writeBytes(newDeviceEphPublicKey32)
            return DomainCrypto.kdf(sodium, ecdh, DomainCrypto.LABEL_PAIRING_SESSION, ctx.toByteArray())
        } finally {
            sodium.zeroMemory(ecdh)
        }
    }

    public fun deriveSasCode(
        sodium: SodiumCrypto,
        sessionKey32: ByteArray,
        relayId: Uuid16,
        trustedEphPublicKey32: ByteArray,
        newDeviceEphPublicKey32: ByteArray,
        newDeviceSignPublicKey32: ByteArray,
        newDeviceKexPublicKey32: ByteArray,
    ): LirihResult<String> {
        val ctx = BinaryWriter(16 + 32 * 4)
        ctx.writeUuid(relayId)
        ctx.writeBytes(trustedEphPublicKey32)
        ctx.writeBytes(newDeviceEphPublicKey32)
        ctx.writeBytes(newDeviceSignPublicKey32)
        ctx.writeBytes(newDeviceKexPublicKey32)
        val digest =
            when (val res = DomainCrypto.kdf(sodium, sessionKey32, DomainCrypto.LABEL_PAIRING_SAS, ctx.toByteArray())) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val raw =
            ((digest[0].toLong() and 0xFFL) shl 24) or
                ((digest[1].toLong() and 0xFFL) shl 16) or
                ((digest[2].toLong() and 0xFFL) shl 8) or
                (digest[3].toLong() and 0xFFL)
        val code = (raw % 1_000_000L).toInt()
        return LirihResult.Ok(code.toString().padStart(6, '0'))
    }

    public fun encryptProvisioning(
        sodium: SodiumCrypto,
        random: RandomSource,
        sessionKey32: ByteArray,
        relayId: Uuid16,
        pkg: ProvisioningPackage,
    ): LirihResult<ByteArray> {
        val nonce = random.nextBytes(SodiumCrypto.AEAD_NONCE_BYTES)
        val aad = BinaryWriter(16).apply { writeUuid(relayId) }.toByteArray()
        return when (val ct = sodium.aeadEncrypt(sessionKey32, nonce, pkg.encode(), aad)) {
            is LirihResult.Err -> ct
            is LirihResult.Ok -> LirihResult.Ok(nonce + ct.value)
        }
    }

    public fun decryptProvisioning(
        sodium: SodiumCrypto,
        sessionKey32: ByteArray,
        relayId: Uuid16,
        wireBytes: ByteArray,
    ): LirihResult<ProvisioningPackage> {
        if (wireBytes.size < SodiumCrypto.AEAD_NONCE_BYTES + SodiumCrypto.AEAD_TAG_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Truncated provisioning ciphertext"))
        }
        val nonce = wireBytes.copyOfRange(0, SodiumCrypto.AEAD_NONCE_BYTES)
        val ct = wireBytes.copyOfRange(SodiumCrypto.AEAD_NONCE_BYTES, wireBytes.size)
        val aad = BinaryWriter(16).apply { writeUuid(relayId) }.toByteArray()
        return when (val pt = sodium.aeadDecrypt(sessionKey32, nonce, ct, aad)) {
            is LirihResult.Err -> pt
            is LirihResult.Ok -> ProvisioningPackage.decode(pt.value)
        }
    }
}
