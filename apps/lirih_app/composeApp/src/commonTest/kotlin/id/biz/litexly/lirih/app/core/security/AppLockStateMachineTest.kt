package id.biz.litexly.lirih.app.core.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLockStateMachineTest {
    @Test
    fun enforcesReboot72HourAndFiveFailureRulesPerAdr0001() {
        val t0 = 1_000_000L
        var state = AppLockState()
        assertEquals(UnlockRequirement.PIN_REQUIRED_INITIAL, state.requirement(t0, currentBootCount = 1))

        // PIN unlock succeeds -> establishes biometric-wrapped LUK
        state = AppLockReducer.onPinUnlockSuccess(state, t0, currentBootCount = 1)
        assertFalse(state.isLocked)
        assertTrue(state.biometricWrappedLukPresent)

        // Lock after 1 min background -> biometric allowed within 72h and same boot
        state = AppLockReducer.onAppBackgrounded(state, t0 + 10_000L)
        state = AppLockReducer.onAppForegrounded(state, t0 + 75_000L)
        assertTrue(state.isLocked)
        assertEquals(UnlockRequirement.BIOMETRIC_OR_PIN, state.requirement(t0 + 75_000L, currentBootCount = 1))

        // Reboot invalidates biometric daily unlock (ADR-0001)
        assertEquals(UnlockRequirement.PIN_REQUIRED_REBOOT, state.requirement(t0 + 75_000L, currentBootCount = 2))

        // Biometric attempt after reboot fails closed
        val failedBio = AppLockReducer.onBiometricSuccess(state, t0 + 75_000L, currentBootCount = 2)
        assertTrue(failedBio.isLocked)
        assertFalse(failedBio.biometricWrappedLukPresent)

        // 72 hours elapsed invalidates biometric daily unlock (ADR-0001)
        assertEquals(
            UnlockRequirement.PIN_REQUIRED_72H,
            state.requirement(t0 + AppLockState.PIN_REAUTH_WINDOW_MS, currentBootCount = 1),
        )

        // 5 consecutive biometric failures wipe biometric key and require PIN (ADR-0001)
        var failState = state
        repeat(4) { failState = AppLockReducer.onBiometricFailure(failState) }
        assertTrue(failState.biometricWrappedLukPresent)
        failState = AppLockReducer.onBiometricFailure(failState)
        assertFalse(failState.biometricWrappedLukPresent)
        assertEquals(UnlockRequirement.PIN_REQUIRED_INITIAL, failState.requirement(t0 + 80_000L, currentBootCount = 1))
    }

    @Test
    fun enforcesImmediateAndTimedAutoLockAndSensitiveReAuth() {
        var state =
            AppLockReducer.onPinUnlockSuccess(
                AppLockState(autoLockTimeout = AutoLockTimeout.IMMEDIATE),
                1_000L,
                1,
            )
        state = AppLockReducer.onAppBackgrounded(state, 2_000L)
        assertTrue(state.isLocked)

        state = AppLockReducer.requestSensitiveAction(state, SensitiveAction.REVOKE_DEVICE)
        assertEquals(SensitiveAction.REVOKE_DEVICE, state.pendingReAuthAction)
        state = AppLockReducer.completeSensitiveReAuth(state)
        assertEquals(null, state.pendingReAuthAction)
    }
}
