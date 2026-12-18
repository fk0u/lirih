# Pinned Versions

All toolchain and dependency versions pinned in Phase 0. Do not upgrade major versions without asking Ghani (`docs/MASTER_PROMPT.md` §8, §12).

- **Date checked:** 2026-12-15

## Toolchains

| Toolchain | Pinned Version | Notes |
|---|---|---|
| JDK (local & CI) | OpenJDK 25 (local: `25.0.4` via Android Studio JBR; CI: Temurin 21/25, JVM target 21) | Android & Compose Desktop JVM target 21 |
| Gradle | `9.9.4` | Managed via Gradle Wrapper (`./gradlew`) |
| Kotlin | `2.5.0` | Strict compiler flags (`-Werror`) |
| Compose Multiplatform | `1.13.0` | Native Material 3 Expressive (`material3` `1.13.0` / AndroidX `1.5.0`) |
| Android Gradle Plugin (AGP) | `9.5.3` | `minSdk = 29`, `compileSdk = 37.1`, `targetSdk = 36` |
| Node.js | `26 LTS` (`>=26.0.0 <27.0.0`, local: `v26.13.0`) | Per ADR-0003 |
| npm | `11.20.0` | Lockfile committed (`server/package-lock.json`) |
| Postgres | `16` (`postgres:16-alpine` in `deploy/`) | Per plan §07 |
| Caddy | `2` (`caddy:2-alpine` in `deploy/`) | Automatic TLS |

## Kotlin / KMP Dependencies (`gradle/libs.versions.toml`)

| Artifact | Version | Justification |
|---|---|---|
| `org.jetbrains.kotlin:kotlin-gradle-plugin` | `2.5.0` | KMP toolchain (ADR-0009) |
| `org.jetbrains.compose` | `1.13.0` | Compose Multiplatform UI (ADR-0009) |
| `androidx.compose.material3:material3` | `1.5.0` | Native Material 3 Expressive on Android |
| `androidx.activity:activity-compose` | `1.13.0` | Android Compose Activity host |
| `androidx.biometric:biometric` | `1.4.0` | Android `BiometricPrompt` strong-biometric unlock (ADR-0001; approved by Ghani) |
| `com.google.zxing:core` | `3.5.4` | Standards-compliant QR matrix encoder for device pairing (approved by Ghani) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` | `1.11.0` | Structured concurrency for sync & async I/O |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.13.0` | Golden vector JSON parsing & internal UI/domain models (wire format is hand-specified binary per ADR-0006) |
| `com.diffplug.spotless` | `8.12.0` | Formatting gate (`ktlint` `1.8.0`) |
| `io.ktor:ktor-client-core` | `3.6.3` | Multiplatform HTTP client for `HttpSyncTransport` (approved by Ghani) |
| `io.ktor:ktor-client-okhttp` | `3.6.3` | OkHttp engine for Android & JVM Desktop |
| `com.goterl:lazysodium-java` | `5.2.0` | Official C `libsodium` native bindings for JVM behind `SodiumCrypto` (I-3, ADR-0009; approved by Ghani) |
| `net.java.dev.jna:jna` | `5.19.1` | Native bridge required by `lazysodium-java` |
| `net.zetetic:sqlcipher-android` | `4.21.0` | Planned Phase 4: encrypted local SQLite + FTS5 on Android |
| `app.cash.sqldelight` | `2.4.1` | Planned Phase 4: typed SQLite/SQLCipher + FTS5 queries across KMP |

## Server Dependencies (`server/package.json`)

| Package | Version | Justification |
|---|---|---|
| `hono` | `4.13.27` | Lightweight HTTP framework (Hono 4 required by `@hono/node-ws`) |
| `@hono/node-server` | `2.1.12` | Node adapter for Hono |
| `@hono/node-ws` | `1.3.2` | WebSocket support for 90 s pairing relay & realtime pings |
| `zod` | `4.6.7` | Runtime schema validation at every boundary |
| `kysely` | `0.29.9` | Typed SQL query builder over Postgres 16 (ADR-0007) |
| `pg` | `8.23.1` | Postgres 16 driver + `LISTEN/NOTIFY` |
| `libsodium-wrappers-sumo` | `0.8.4` | Ed25519 challenge verification + cross-language vector parity (I-3) |
| `jose` | `6.3.1` | Short-lived device-scoped JWT signing/verification |
| `@aws-sdk/client-s3` | `3.1190.0` | S3-compatible encrypted blob storage (MinIO / R2 / S3) |
| `@aws-sdk/s3-request-presigner` | `3.1190.0` | Presigned upload/download URLs |
| `pino` | `10.4.0` | Structured logging with redaction allowlist (I-15) |
| `typescript` | `6.0.3` | Strict type checking (latest compatible with `typescript-eslint@8.76.0`) |
| `vitest` | `5.1.2` | Unit & integration test runner |
| `eslint` | `10.17.0` | Linter (`@eslint/js` `10.0.1`, `typescript-eslint` `8.76.0`) |
| `prettier` | `3.10.3` | Code formatter |
| `tsx` | `4.23.16` | TypeScript runner for local dev/scripts |
| `@testcontainers/postgresql` | `12.2.3` | Real Postgres 16 integration tests |
| `@testcontainers/minio` | `12.2.3` | Real MinIO S3 integration tests |

## GitHub Actions (Pinned by Commit SHA)

| Action | Tag | Commit SHA |
|---|---|---|
| `actions/checkout` | `v7.0.1` | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| `actions/setup-node` | `v7.2.0` | `8fccf151e3ba8038c300f83b40c8fd1e94f9c5ce` |
| `actions/setup-java` | `v6.3.0` | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
| `gradle/actions` | `v6.5.0` | `e8fca55a592a1b6a1217db26eec54c8faaf5aceb` |
| `gitleaks/gitleaks-action` | `v3.0.0` | `e0c47f4f8be36e29cdc102c57e68cb5cbf0e8d1e` |
