# ADR-0009: Kotlin Multiplatform + Compose Multiplatform for Client and Core

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-1, I-3, I-4, I-17, I-19, I-20

## Context

`docs/Lirih-Plan.pdf` §07 originally proposed Flutter (Dart) for `apps/lirih_app` and `packages/lirih_core`. During Phase 0 evaluation, two practical factors emerged:

1. **Native Material 3 Expressive:** Lirih's visual identity (`assets/brand/tokens.json` and `docs/Lirih-Brand-Identity.pdf`) relies heavily on Material 3 Expressive (spring physics, shape morphing, expressive components, WCAG AA contrast). Jetpack Compose (`androidx.compose.material3`) and Compose Multiplatform receive first-party Material 3 Expressive APIs directly from Google/JetBrains, whereas Flutter requires manual reimplementation.
2. **First-class Android security & SQLCipher:** Android Keystore (StrongBox/TEE), `BiometricPrompt`, `FLAG_SECURE`, `EXTRA_IS_SENSITIVE`, Share Sheet, Quick Settings Tile, and `net.zetetic:sqlcipher-android` integrate directly in Kotlin with zero platform-channel boilerplate. Meanwhile, Flutter's `sqlcipher_flutter_libs` reached EOL (`0.7.0+eol`).

## Decision

Adopt **Kotlin Multiplatform (KMP) + Compose Multiplatform (CMP)** for the client monorepo:

- `packages/lirih_core/`: Pure Kotlin Multiplatform module (`commonMain`, JVM + Android; iOS/macOS in Phase 2) containing all protocol, crypto, device log, sync, and HLC logic. **Zero UI / Compose imports.**
- `apps/lirih_app/`: Compose Multiplatform app targeting **Android (minSdk 29)** and **Desktop JVM (Windows, Linux; macOS in Phase 2; iOS in Phase 2)**, using native Jetpack Compose Material 3 Expressive on Android and Compose Multiplatform Material 3 on Desktop.
- `tools/vectorgen/`: Kotlin/JVM CLI using a test-only seeded RNG seam (I-1) to generate frozen JSON golden vectors under `spec/test-vectors/v1/` consumed by both Kotlin (`lirih_core`) and TypeScript (`server/`).
- **libsodium binding (I-3):** Define a thin `expect/actual` `SodiumCrypto` abstraction in `lirih_core` covering only the high-level libsodium APIs in I-3, backed by the official C `libsodium` library (JNI/JNA on Android & JVM Desktop; C-interop on iOS/macOS in Phase 2). No third-party crypto reimplementations.
- **Hardware keys (I-4):** Direct Kotlin implementations in `androidMain` (Android Keystore StrongBox/TEE + `BiometricPrompt`) and `desktopMain` (DPAPI / libsecret / Keychain via JNA).
- **UI Architecture:** Feature-first **MVI** (`UiState`, `UiIntent`, `UiEffect`) in `apps/lirih_app/composeApp` (`core/{mvi,theme,navigation}`, `platform/`, `feature/<name>/{data,domain,presentation}`), keeping security-sensitive state machines (unlock, re-auth, pairing, revoke) explicit and deterministic.
- **Local DB:** SQLDelight + SQLCipher (`net.zetetic:sqlcipher-android` on Android; SQLCipher/SQLite3MultipleCiphers on JVM Desktop) with FTS5 on-device only.

## Consequences

- Native Material 3 Expressive support and zero-bridge Android security integration.
- Single language (Kotlin) across protocol core, Android, and Desktop, while keeping `server/` in TypeScript (Hono 4 on Node 26 LTS) for cross-language golden vector verification.
- Desktop distribution bundles a JRE (~60–80 MB installer), which is accepted for a local-first desktop app.
- **Deviation from `Lirih-Plan.pdf` §07:** KMP + Compose Multiplatform replaces Flutter/Dart. Per `docs/MASTER_PROMPT.md` §2, this ADR supersedes the plan on client stack selection.
