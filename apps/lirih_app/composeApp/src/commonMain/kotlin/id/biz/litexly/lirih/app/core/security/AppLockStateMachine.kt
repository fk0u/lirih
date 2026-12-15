package id.biz.litexly.lirih.app.core.security

/** Auto-lock timeout options (§10 Phase 4). */
enum class AutoLockTimeout(
    val durationMs: Long,
    val label: String,
) {
    IMMEDIATE(0L, "Immediate"),
    ONE_MINUTE(60_000L, "1 min"),
    FIVE_MINUTES(300_000L, "5 min"),
}

/** Sensitive actions that always require fresh re-authentication (§6.10, §10 Phase 4). */
enum class SensitiveAction {
    ADD_DEVICE,
    REVOKE_DEVICE,
    EXPORT_NOTES,
    VIEW_RECOVERY_KEY,
    DELETE_VAULT,
}

enum class UnlockRequirement {
    UNLOCKED,
    BIOMETRIC_OR_PIN,
    PIN_REQUIRED_REBOOT,
    PIN_REQUIRED_72H,
    PIN_REQUIRED_5_FAILURES,
    PIN_REQUIRED_INITIAL,
}

data class AppLockState(
    val isLocked: Boolean = true,
    val biometricEnabled: Boolean = true,
    val biometricWrappedLukPresent: Boolean = false,
    val lastPinUnlockMs: Long = 0L,
    val lastPinUnlockBootCount: Int = -1,
    val consecutiveBiometricFailures: Int = 0,
    val lastBackgroundedMs: Long? = null,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.ONE_MINUTE,
    val pendingReAuthAction: SensitiveAction? = null,
) {
    fun requirement(
        nowMs: Long,
        currentBootCount: Int,
    ): UnlockRequirement {
        if (!isLocked) return UnlockRequirement.UNLOCKED
        if (!biometricEnabled || !biometricWrappedLukPresent) {
            return UnlockRequirement.PIN_REQUIRED_INITIAL
        }
        // ADR-0001: invalidate biometric daily unlock on reboot
        if (currentBootCount != lastPinUnlockBootCount) {
            return UnlockRequirement.PIN_REQUIRED_REBOOT
        }
        // ADR-0001: invalidate after 72 hours since last PIN unlock
        if (nowMs - lastPinUnlockMs >= PIN_REAUTH_WINDOW_MS) {
            return UnlockRequirement.PIN_REQUIRED_72H
        }
        // ADR-0001: invalidate after 5 consecutive biometric failures
        if (consecutiveBiometricFailures >= MAX_BIOMETRIC_FAILURES) {
            return UnlockRequirement.PIN_REQUIRED_5_FAILURES
        }
        return UnlockRequirement.BIOMETRIC_OR_PIN
    }

    companion object {
        const val PIN_REAUTH_WINDOW_MS: Long = 72L * 3_600_000L
        const val MAX_BIOMETRIC_FAILURES: Int = 5
    }
}

/** Pure deterministic state transitions for ADR-0001 unlock & auto-lock. */
object AppLockReducer {
    fun onPinUnlockSuccess(
        state: AppLockState,
        nowMs: Long,
        currentBootCount: Int,
    ): AppLockState =
        state.copy(
            isLocked = false,
            biometricWrappedLukPresent = state.biometricEnabled,
            lastPinUnlockMs = nowMs,
            lastPinUnlockBootCount = currentBootCount,
            consecutiveBiometricFailures = 0,
            lastBackgroundedMs = null,
            pendingReAuthAction = null,
        )

    fun onBiometricSuccess(
        state: AppLockState,
        nowMs: Long,
        currentBootCount: Int,
    ): AppLockState {
        if (state.requirement(nowMs, currentBootCount) != UnlockRequirement.BIOMETRIC_OR_PIN) {
            // Fail closed: biometric cannot bypass reboot / 72h / 5-failure PIN rule
            return state.copy(isLocked = true, biometricWrappedLukPresent = false)
        }
        return state.copy(
            isLocked = false,
            consecutiveBiometricFailures = 0,
            lastBackgroundedMs = null,
            pendingReAuthAction = null,
        )
    }

    fun onBiometricFailure(state: AppLockState): AppLockState {
        val nextFailures = state.consecutiveBiometricFailures + 1
        val wiped = nextFailures >= AppLockState.MAX_BIOMETRIC_FAILURES
        return state.copy(
            consecutiveBiometricFailures = nextFailures,
            biometricWrappedLukPresent = if (wiped) false else state.biometricWrappedLukPresent,
        )
    }

    fun onAppBackgrounded(
        state: AppLockState,
        nowMs: Long,
    ): AppLockState =
        if (state.autoLockTimeout == AutoLockTimeout.IMMEDIATE) {
            state.copy(isLocked = true, lastBackgroundedMs = nowMs)
        } else {
            state.copy(lastBackgroundedMs = nowMs)
        }

    fun onAppForegrounded(
        state: AppLockState,
        nowMs: Long,
    ): AppLockState {
        val bg = state.lastBackgroundedMs ?: return state
        val elapsed = nowMs - bg
        return if (elapsed >= state.autoLockTimeout.durationMs) {
            state.copy(isLocked = true, lastBackgroundedMs = null)
        } else {
            state.copy(lastBackgroundedMs = null)
        }
    }

    fun requestSensitiveAction(
        state: AppLockState,
        action: SensitiveAction,
    ): AppLockState = state.copy(pendingReAuthAction = action)

    fun completeSensitiveReAuth(state: AppLockState): AppLockState = state.copy(pendingReAuthAction = null)
}
