package id.biz.litexly.lirih.core.hlc

import id.biz.litexly.lirih.core.codec.BinaryReader
import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult

/**
 * 28-byte Hybrid Logical Clock timestamp (`spec/protocol.md` §12).
 *
 * Provides a strict total order across offline devices for per-field LWW.
 */
public data class HlcTimestamp(
    public val physicalMs: Long,
    public val logical: Long,
    public val deviceId: Uuid16,
) : Comparable<HlcTimestamp> {
    init {
        require(physicalMs >= 0L) { "physicalMs must be >= 0" }
        require(logical in 0L..0xFFFF_FFFFL) { "logical must fit in u32" }
    }

    override fun compareTo(other: HlcTimestamp): Int {
        val p = physicalMs.compareTo(other.physicalMs)
        if (p != 0) return p
        val l = logical.compareTo(other.logical)
        if (l != 0) return l
        return deviceId.compareTo(other.deviceId)
    }

    public fun encode(): ByteArray {
        val w = BinaryWriter(WIRE_SIZE)
        w.writeU64(physicalMs)
        w.writeU32(logical)
        w.writeUuid(deviceId)
        return w.toByteArray()
    }

    public companion object {
        public const val WIRE_SIZE: Int = 28
        public const val MAX_DRIFT_MS: Long = 60_000L

        public fun decode(bytes: ByteArray): LirihResult<HlcTimestamp> {
            if (bytes.size != WIRE_SIZE) {
                return LirihResult.Err(
                    LirihError.InvalidEncoding("HLC must be $WIRE_SIZE bytes, got ${bytes.size}"),
                )
            }
            val r = BinaryReader(bytes)
            val pt =
                when (val res = r.readU64()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val logical =
                when (val res = r.readU32()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            val deviceId =
                when (val res = r.readUuid()) {
                    is LirihResult.Ok -> res.value
                    is LirihResult.Err -> return res
                }
            return LirihResult.Ok(HlcTimestamp(pt, logical, deviceId))
        }

        public fun tickLocal(
            local: HlcTimestamp,
            nowMs: Long,
            selfDeviceId: Uuid16,
        ): HlcTimestamp =
            if (nowMs > local.physicalMs) {
                HlcTimestamp(nowMs, 0L, selfDeviceId)
            } else {
                HlcTimestamp(local.physicalMs, local.logical + 1L, selfDeviceId)
            }

        public fun receiveRemote(
            local: HlcTimestamp,
            remote: HlcTimestamp,
            nowMs: Long,
            selfDeviceId: Uuid16,
            maxDriftMs: Long = MAX_DRIFT_MS,
        ): LirihResult<HlcTimestamp> {
            if (remote.physicalMs > nowMs + maxDriftMs) {
                return LirihResult.Err(
                    LirihError.ClockDriftExceeded("Remote HLC exceeds max drift of ${maxDriftMs}ms"),
                )
            }
            val pt = maxOf(local.physicalMs, remote.physicalMs, nowMs)
            val logical =
                when {
                    pt == local.physicalMs && pt == remote.physicalMs -> {
                        maxOf(local.logical, remote.logical) + 1L
                    }

                    pt == local.physicalMs -> {
                        local.logical + 1L
                    }

                    pt == remote.physicalMs -> {
                        remote.logical + 1L
                    }

                    else -> {
                        0L
                    }
                }
            return LirihResult.Ok(HlcTimestamp(pt, logical, selfDeviceId))
        }
    }
}
