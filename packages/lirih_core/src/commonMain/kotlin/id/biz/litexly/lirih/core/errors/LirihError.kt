package id.biz.litexly.lirih.core.errors

/** Explicit result type at all protocol and crypto module boundaries. */
public sealed interface LirihResult<out T> {
    public data class Ok<out T>(
        public val value: T,
    ) : LirihResult<T>

    public data class Err(
        public val error: LirihError,
    ) : LirihResult<Nothing>
}

public inline fun <T, R> LirihResult<T>.map(transform: (T) -> R): LirihResult<R> =
    when (this) {
        is LirihResult.Ok -> LirihResult.Ok(transform(value))
        is LirihResult.Err -> this
    }

public inline fun <T, R> LirihResult<T>.flatMap(transform: (T) -> LirihResult<R>): LirihResult<R> =
    when (this) {
        is LirihResult.Ok -> transform(value)
        is LirihResult.Err -> this
    }

public fun <T> LirihResult<T>.getOrNull(): T? =
    when (this) {
        is LirihResult.Ok -> value
        is LirihResult.Err -> null
    }

/**
 * Distinct, typed error family for protocol, crypto, and codec verification.
 *
 * Security-sensitive messages MUST NOT include secret bytes, note content,
 * PINs, or real vault/device IDs (I-5, I-14).
 */
public sealed class LirihError(
    public val code: String,
    public val detail: String,
) {
    /** AEAD auth failure, invalid Ed25519 signature, bad padding, or zero X25519 shared secret. */
    public class TamperDetected(
        detail: String,
    ) : LirihError("TAMPER_DETECTED", detail)

    /** Op seq <= last_seq with identical or older state (I-8). */
    public class RollbackOrReplayDetected(
        detail: String,
    ) : LirihError("ROLLBACK_OR_REPLAY", detail)

    /** Two distinct ops observed for the same (device_id, seq) (I-8). */
    public class ForkDetected(
        detail: String,
    ) : LirihError("FORK_DETECTED", detail)

    /** Op seq > last_seq + 1 (I-8). */
    public class SequenceGapDetected(
        detail: String,
    ) : LirihError("SEQUENCE_GAP", detail)

    /** prev_hash mismatch in op log or device log (I-8, I-9). */
    public class ChainBreakDetected(
        detail: String,
    ) : LirihError("CHAIN_BREAK", detail)

    /** Op or device log entry signed by a device not present in the verified device log (I-9). */
    public class UnknownDevice(
        detail: String,
    ) : LirihError("UNKNOWN_DEVICE", detail)

    /** Op signed by a device that has been revoked (I-10). */
    public class RevokedDevice(
        detail: String,
    ) : LirihError("REVOKED_DEVICE", detail)

    /** Action attempted by a device still within its 24-hour probation window (I-9). */
    public class ProbationViolation(
        detail: String,
    ) : LirihError("PROBATION_VIOLATION", detail)

    /** Op vault_id does not match the local vault (I-7, I-8). */
    public class CrossVaultSplice(
        detail: String,
    ) : LirihError("CROSS_VAULT_SPLICE", detail)

    /** Op epoch is invalid, regressed, or unknown for the signing device (I-8, I-10). */
    public class EpochMismatch(
        detail: String,
    ) : LirihError("EPOCH_MISMATCH", detail)

    /** Record uses a newer v or suite; store raw and prompt update (I-19). */
    public class UnsupportedVersion(
        public val v: Int,
        public val suite: Int,
    ) : LirihError("UNSUPPORTED_VERSION", "Unsupported protocol v=$v suite=$suite")

    /** Malformed wire lengths, unknown enum values, or truncated buffers. */
    public class InvalidEncoding(
        detail: String,
    ) : LirihError("INVALID_ENCODING", detail)

    /** Pairing QR expired (I-12). */
    public class ExpiredPairing(
        detail: String,
    ) : LirihError("EXPIRED_PAIRING", detail)

    /** Auth challenge expired. */
    public class ExpiredChallenge(
        detail: String,
    ) : LirihError("EXPIRED_CHALLENGE", detail)

    /** Remote HLC physical timestamp exceeds allowed clock drift bound. */
    public class ClockDriftExceeded(
        detail: String,
    ) : LirihError("CLOCK_DRIFT_EXCEEDED", detail)

    /** Attachment exceeds MVP 25 MiB bucket limit. */
    public class AttachmentTooLarge(
        detail: String,
    ) : LirihError("ATTACHMENT_TOO_LARGE", detail)

    /** Invalid BIP39 recovery mnemonic or checksum mismatch. */
    public class InvalidMnemonic(
        detail: String,
    ) : LirihError("INVALID_MNEMONIC", detail)

    override fun toString(): String = "$code($detail)"
}
