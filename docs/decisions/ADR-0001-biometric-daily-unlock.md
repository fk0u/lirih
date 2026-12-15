# ADR-0001: Biometric Daily Unlock vs. PIN-Derived Local Unlock Key

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-2, I-4, I-5

## Context

The Local Unlock Key (LUK) mixes `Argon2id(PIN, local_salt)` with a hardware-gated Device Wrapping Key (DWK) secret. Requiring the user to type their PIN on every app open fails the "as fast as WhatsApp" UX bar, so the plan specifies biometrics for daily unlock while still requiring the PIN after reboot, after 72 hours, or after 5 consecutive biometric failures.

## Decision

After a successful PIN unlock:

1. Wrap the LUK with a **second hardware-backed keystore key** gated by per-use OS biometric authentication (`setUserAuthenticationParameters(0, AUTH_BIOMETRIC_STRONG)` on Android; biometric-only access control on iOS when added in Phase 2).
2. Store metadata alongside the biometric-wrapped LUK recording the OS boot count (`Settings.Global.BOOT_COUNT` on Android), unlock timestamp, and consecutive biometric failure count.
3. **Invalidate and erase** the biometric-wrapped LUK whenever any of the following occurs:
   - Device reboot (boot count mismatch),
   - 72 hours elapsed since the last PIN unlock,
   - 5 consecutive biometric authentication failures.
4. When invalidated, the user must unlock with their PIN/passphrase to re-derive the LUK and re-establish the biometric-wrapped copy.

## Consequences

- Daily unlocks require one biometric touch with hardware-enforced authentication.
- The Vault Key remains 256-bit random and never derived from the PIN (I-2).
- Reboot / 72 h / 5-failure rules are enforced explicitly in the unlock state machine and tested in `lirih_app`.
