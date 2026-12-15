package id.biz.litexly.lirih.core.codec

import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * 16-byte raw UUID used on the wire (RFC 4122 / RFC 9562).
 *
 * [toString] is intentionally redacted so real vault/device IDs never leak
 * into logs or exception messages (I-14).
 */
public class Uuid16 private constructor(
    private val raw: ByteArray,
) : Comparable<Uuid16> {
    public fun toByteArray(): ByteArray = raw.copyOf()

    public fun toHex(): String = raw.toHexString()

    override fun compareTo(other: Uuid16): Int {
        for (i in 0 until SIZE) {
            val a = raw[i].toInt() and 0xFF
            val b = other.raw[i].toInt() and 0xFF
            if (a != b) return a - b
        }
        return 0
    }

    override fun equals(other: Any?): Boolean = this === other || (other is Uuid16 && raw.contentEquals(other.raw))

    override fun hashCode(): Int = raw.contentHashCode()

    override fun toString(): String = "Uuid16(redacted)"

    public companion object {
        public const val SIZE: Int = 16

        public val ZERO: Uuid16 = Uuid16(ByteArray(SIZE))

        public fun fromBytes(bytes: ByteArray): LirihResult<Uuid16> {
            if (bytes.size != SIZE) {
                return LirihResult.Err(
                    LirihError.InvalidEncoding("UUID must be exactly $SIZE bytes"),
                )
            }
            return LirihResult.Ok(Uuid16(bytes.copyOf()))
        }

        public fun fromHex(hex: String): LirihResult<Uuid16> {
            val clean = hex.replace("-", "")
            return when (val decoded = clean.hexToBytes()) {
                is LirihResult.Err -> decoded
                is LirihResult.Ok -> fromBytes(decoded.value)
            }
        }
    }
}

/** Big-endian binary encoder for canonical wire layouts (ADR-0006). */
public class BinaryWriter(
    initialCapacity: Int = 128,
) {
    private var buf: ByteArray = ByteArray(initialCapacity)
    private var pos: Int = 0

    private fun ensureCapacity(extra: Int) {
        val needed = pos + extra
        if (needed <= buf.size) return
        var newCap = buf.size.coerceAtLeast(32)
        while (newCap < needed) newCap *= 2
        buf = buf.copyOf(newCap)
    }

    public fun writeU8(value: Int) {
        require(value in 0..0xFF) { "u8 out of range" }
        ensureCapacity(1)
        buf[pos++] = value.toByte()
    }

    public fun writeU16(value: Int) {
        require(value in 0..0xFFFF) { "u16 out of range" }
        ensureCapacity(2)
        buf[pos++] = (value ushr 8).toByte()
        buf[pos++] = value.toByte()
    }

    public fun writeU32(value: Long) {
        require(value in 0L..0xFFFF_FFFFL) { "u32 out of range" }
        ensureCapacity(4)
        buf[pos++] = (value ushr 24).toByte()
        buf[pos++] = (value ushr 16).toByte()
        buf[pos++] = (value ushr 8).toByte()
        buf[pos++] = value.toByte()
    }

    public fun writeU64(value: Long) {
        require(value >= 0L) { "u64 must be non-negative" }
        ensureCapacity(8)
        buf[pos++] = (value ushr 56).toByte()
        buf[pos++] = (value ushr 48).toByte()
        buf[pos++] = (value ushr 40).toByte()
        buf[pos++] = (value ushr 32).toByte()
        buf[pos++] = (value ushr 24).toByte()
        buf[pos++] = (value ushr 16).toByte()
        buf[pos++] = (value ushr 8).toByte()
        buf[pos++] = value.toByte()
    }

    public fun writeBytes(bytes: ByteArray) {
        ensureCapacity(bytes.size)
        bytes.copyInto(buf, pos)
        pos += bytes.size
    }

    public fun writeUuid(uuid: Uuid16) {
        writeBytes(uuid.toByteArray())
    }

    public fun writeU16Prefixed(bytes: ByteArray) {
        writeU16(bytes.size)
        writeBytes(bytes)
    }

    public fun writeU32Prefixed(bytes: ByteArray) {
        writeU32(bytes.size.toLong())
        writeBytes(bytes)
    }

    public fun toByteArray(): ByteArray = buf.copyOf(pos)
}

/** Bounds-checked big-endian binary decoder that fails closed (I-6, ADR-0006). */
public class BinaryReader(
    private val data: ByteArray,
) {
    public var offset: Int = 0
        private set

    public val remaining: Int
        get() = data.size - offset

    private fun requireRemaining(n: Int): LirihError? {
        if (n < 0 || remaining < n) {
            return LirihError.InvalidEncoding("Unexpected EOF: need $n bytes, have $remaining")
        }
        return null
    }

    public fun readU8(): LirihResult<Int> {
        requireRemaining(1)?.let { return LirihResult.Err(it) }
        return LirihResult.Ok(data[offset++].toInt() and 0xFF)
    }

    public fun readU16(): LirihResult<Int> {
        requireRemaining(2)?.let { return LirihResult.Err(it) }
        val v =
            ((data[offset].toInt() and 0xFF) shl 8) or
                (data[offset + 1].toInt() and 0xFF)
        offset += 2
        return LirihResult.Ok(v)
    }

    public fun readU32(): LirihResult<Long> {
        requireRemaining(4)?.let { return LirihResult.Err(it) }
        val v =
            ((data[offset].toLong() and 0xFFL) shl 24) or
                ((data[offset + 1].toLong() and 0xFFL) shl 16) or
                ((data[offset + 2].toLong() and 0xFFL) shl 8) or
                (data[offset + 3].toLong() and 0xFFL)
        offset += 4
        return LirihResult.Ok(v)
    }

    public fun readU64(): LirihResult<Long> {
        requireRemaining(8)?.let { return LirihResult.Err(it) }
        val v =
            ((data[offset].toLong() and 0xFFL) shl 56) or
                ((data[offset + 1].toLong() and 0xFFL) shl 48) or
                ((data[offset + 2].toLong() and 0xFFL) shl 40) or
                ((data[offset + 3].toLong() and 0xFFL) shl 32) or
                ((data[offset + 4].toLong() and 0xFFL) shl 24) or
                ((data[offset + 5].toLong() and 0xFFL) shl 16) or
                ((data[offset + 6].toLong() and 0xFFL) shl 8) or
                (data[offset + 7].toLong() and 0xFFL)
        offset += 8
        if (v < 0L) {
            return LirihResult.Err(LirihError.InvalidEncoding("u64 exceeds signed Long range"))
        }
        return LirihResult.Ok(v)
    }

    public fun readBytes(length: Int): LirihResult<ByteArray> {
        requireRemaining(length)?.let { return LirihResult.Err(it) }
        val out = data.copyOfRange(offset, offset + length)
        offset += length
        return LirihResult.Ok(out)
    }

    public fun readUuid(): LirihResult<Uuid16> =
        when (val bytes = readBytes(Uuid16.SIZE)) {
            is LirihResult.Err -> bytes
            is LirihResult.Ok -> Uuid16.fromBytes(bytes.value)
        }

    public fun readU16Prefixed(): LirihResult<ByteArray> =
        when (val len = readU16()) {
            is LirihResult.Err -> len
            is LirihResult.Ok -> readBytes(len.value)
        }

    public fun readU32Prefixed(): LirihResult<ByteArray> =
        when (val len = readU32()) {
            is LirihResult.Err -> {
                len
            }

            is LirihResult.Ok -> {
                if (len.value > Int.MAX_VALUE) {
                    LirihResult.Err(LirihError.InvalidEncoding("Length prefix exceeds max array"))
                } else {
                    readBytes(len.value.toInt())
                }
            }
        }

    public fun ensureFullyRead(): LirihResult<Unit> =
        if (remaining == 0) {
            LirihResult.Ok(Unit)
        } else {
            LirihResult.Err(LirihError.InvalidEncoding("Trailing $remaining unread bytes"))
        }
}

private const val HEX_CHARS: String = "0123456789abcdef"

public fun ByteArray.toHexString(): String {
    val chars = CharArray(size * 2)
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        chars[i * 2] = HEX_CHARS[v ushr 4]
        chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
    }
    return chars.concatToString()
}

public fun String.hexToBytes(): LirihResult<ByteArray> {
    if (length % 2 != 0) {
        return LirihResult.Err(LirihError.InvalidEncoding("Hex string must have even length"))
    }
    val out = ByteArray(length / 2)
    for (i in out.indices) {
        val hi = hexNibble(this[i * 2])
        val lo = hexNibble(this[i * 2 + 1])
        if (hi < 0 || lo < 0) {
            return LirihResult.Err(LirihError.InvalidEncoding("Invalid hex character"))
        }
        out[i] = ((hi shl 4) or lo).toByte()
    }
    return LirihResult.Ok(out)
}

private fun hexNibble(c: Char): Int =
    when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }
