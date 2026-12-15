package id.biz.litexly.lirih.core.attachments

import id.biz.litexly.lirih.core.codec.BinaryReader
import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.crypto.SecretStreamEncrypted
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * Encrypted attachment framing using `crypto_secretstream_xchacha20poly1305`
 * with size bucketing (`spec/protocol.md` §11, I-3, I-16).
 */
public object AttachmentCodec {
    public const val CHUNK_PLAINTEXT_BYTES: Int = 65_536
    public const val LENGTH_PREFIX_BYTES: Int = 8

    /** MVP size buckets (`spec/protocol.md` §11, I-16). */
    public val SIZE_BUCKETS: List<Int> =
        listOf(
            4_096,
            16_384,
            65_536,
            262_144,
            1_048_576,
            4_194_304,
            16_777_216,
            26_214_400,
        )

    public val MAX_PLAINTEXT_BYTES: Int = SIZE_BUCKETS.last() - LENGTH_PREFIX_BYTES

    public fun selectBucket(originalLength: Int): LirihResult<Int> {
        if (originalLength < 0 || originalLength > MAX_PLAINTEXT_BYTES) {
            return LirihResult.Err(
                LirihError.AttachmentTooLarge(
                    "Attachment size $originalLength exceeds MVP max $MAX_PLAINTEXT_BYTES",
                ),
            )
        }
        val needed = originalLength + LENGTH_PREFIX_BYTES
        val bucket = SIZE_BUCKETS.first { it >= needed }
        return LirihResult.Ok(bucket)
    }

    public fun encrypt(
        sodium: SodiumCrypto,
        fileKey32: ByteArray,
        plaintext: ByteArray,
    ): LirihResult<SecretStreamEncrypted> {
        val bucketSize =
            when (val res = selectBucket(plaintext.size)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val framed = ByteArray(bucketSize)
        val lenWriter = BinaryWriter(LENGTH_PREFIX_BYTES)
        lenWriter.writeU64(plaintext.size.toLong())
        lenWriter.toByteArray().copyInto(framed, 0)
        plaintext.copyInto(framed, LENGTH_PREFIX_BYTES)

        val chunks = ArrayList<ByteArray>()
        var offset = 0
        while (offset < framed.size) {
            val end = minOf(offset + CHUNK_PLAINTEXT_BYTES, framed.size)
            chunks.add(framed.copyOfRange(offset, end))
            offset = end
        }
        return sodium.secretStreamEncryptChunks(fileKey32, chunks)
    }

    public fun decrypt(
        sodium: SodiumCrypto,
        fileKey32: ByteArray,
        encrypted: SecretStreamEncrypted,
    ): LirihResult<ByteArray> {
        val chunks =
            when (val res = sodium.secretStreamDecryptChunks(fileKey32, encrypted.header, encrypted.chunks)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        val totalSize = chunks.sumOf { it.size }
        if (totalSize < LENGTH_PREFIX_BYTES || totalSize !in SIZE_BUCKETS) {
            return LirihResult.Err(
                LirihError.TamperDetected("Decrypted attachment does not match a valid size bucket"),
            )
        }
        val combined = ByteArray(totalSize)
        var pos = 0
        for (c in chunks) {
            c.copyInto(combined, pos)
            pos += c.size
        }
        val reader = BinaryReader(combined)
        val originalLen =
            when (val res = reader.readU64()) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        if (originalLen < 0L || originalLen > totalSize - LENGTH_PREFIX_BYTES) {
            return LirihResult.Err(LirihError.TamperDetected("Invalid original attachment length prefix"))
        }
        return LirihResult.Ok(
            combined.copyOfRange(LENGTH_PREFIX_BYTES, LENGTH_PREFIX_BYTES + originalLen.toInt()),
        )
    }
}
