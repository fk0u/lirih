# ADR-0004: KDF Primitive Selection via Native libsodium Bindings

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-3, I-19

## Context

The key hierarchy derives subkeys (Item Keys from Vault Key, LUK from DWK secret + PIN key, Recovery Signing Key from Recovery Key) using domain-separated, versioned labels. `docs/Lirih-Plan.pdf` §03 refers to HKDF; libsodium natively provides BLAKE2b-based KDF (`crypto_kdf_derive_from_key` and keyed `crypto_generichash`) as well as `crypto_kdf_hkdf_sha256` (since libsodium 1.0.19).

## Decision

Use **only** the KDF primitives natively provided by the pinned C `libsodium` library exposed through `lirih_core`'s thin `expect/actual` `SodiumCrypto` binding (ADR-0009), with explicit, versioned domain-separation strings (e.g. `"lirih/v1/item-key"`). Never hand-roll a KDF or add a secondary crypto package.

Exact Suite 1 KDF equations will be verified against both `libsodium` and `libsodium-wrappers-sumo` and frozen in `spec/protocol.md` + `spec/test-vectors/v1/` in Phase 1.

## Consequences

- Strictly preserves I-3 (single crypto library, high-level libsodium APIs only).
- Keeps Kotlin (`lirih_core`) and TypeScript (`libsodium-wrappers-sumo`) 100% aligned on native libsodium functions.
