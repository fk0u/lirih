package id.biz.litexly.lirih.core.malicious

import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.devicelog.SignedDeviceLogEntry
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.ops.OpHeader
import id.biz.litexly.lirih.core.ops.SignedOp
import id.biz.litexly.lirih.core.sync.SyncTransport

/**
 * Controllable in-memory fake server for honest multi-device tests and
 * malicious-server attack simulations (§9).
 */
class ControllableFakeServer : SyncTransport {
    val deviceLogs: MutableMap<Uuid16, MutableList<SignedDeviceLogEntry>> = LinkedHashMap()
    val opsByVault: MutableMap<Uuid16, MutableList<SignedOp>> = LinkedHashMap()

    /** Optional hook to mutate/tamper returned device log entries per call. */
    var deviceLogInterceptor: ((List<SignedDeviceLogEntry>) -> List<SignedDeviceLogEntry>)? = null

    /** Optional hook to reorder/drop/replay/tamper returned ops per call. */
    var opsInterceptor: ((List<SignedOp>) -> List<SignedOp>)? = null

    override fun fetchDeviceLog(vaultId: Uuid16): List<SignedDeviceLogEntry> {
        val raw = deviceLogs[vaultId]?.toList() ?: emptyList()
        return deviceLogInterceptor?.invoke(raw) ?: raw
    }

    override fun appendDeviceLog(
        vaultId: Uuid16,
        entry: SignedDeviceLogEntry,
    ): LirihResult<Unit> {
        deviceLogs.getOrPut(vaultId) { mutableListOf() }.add(entry)
        return LirihResult.Ok(Unit)
    }

    override fun fetchOps(
        vaultId: Uuid16,
        afterSeqByDevice: Map<Uuid16, Long>,
    ): List<SignedOp> {
        val all = opsByVault[vaultId]?.toList() ?: emptyList()
        val filtered =
            all.filter { op ->
                val res = OpHeader.decode(op.headerBytes)
                if (res is LirihResult.Ok) {
                    val last = afterSeqByDevice[res.value.deviceId] ?: 0L
                    res.value.seq > last
                } else {
                    true
                }
            }
        return opsInterceptor?.invoke(filtered) ?: filtered
    }

    override fun pushOp(
        vaultId: Uuid16,
        op: SignedOp,
    ): LirihResult<Unit> {
        opsByVault.getOrPut(vaultId) { mutableListOf() }.add(op)
        return LirihResult.Ok(Unit)
    }
}
