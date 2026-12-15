package id.biz.litexly.lirih.core.sync

import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.devicelog.SignedDeviceLogEntry
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.ops.SignedOp

/**
 * Injected network boundary for `SyncEngine` (§9).
 *
 * The transport represents an **untrusted** server (I-6): `SyncEngine`
 * verifies every returned device-log entry and op cryptographically.
 */
public interface SyncTransport {
    public fun fetchDeviceLog(vaultId: Uuid16): List<SignedDeviceLogEntry>

    public fun appendDeviceLog(
        vaultId: Uuid16,
        entry: SignedDeviceLogEntry,
    ): LirihResult<Unit>

    public fun fetchOps(
        vaultId: Uuid16,
        afterSeqByDevice: Map<Uuid16, Long>,
    ): List<SignedOp>

    public fun pushOp(
        vaultId: Uuid16,
        op: SignedOp,
    ): LirihResult<Unit>
}
