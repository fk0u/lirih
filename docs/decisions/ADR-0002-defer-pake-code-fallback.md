# ADR-0002: Defer 8-Character PAKE Pairing Code Fallback to Phase 2

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-3, I-13, I-20

## Context

The 8-character pairing code fallback (for laptops without cameras) requires a vetted Password-Authenticated Key Exchange (PAKE) such as CPace or SPAKE2 (I-13). No vetted pure-Kotlin/KMP CPace or SPAKE2 implementation exists, and implementing a PAKE from scratch is explicitly prohibited.

## Decision

Defer the 8-character PAKE pairing code fallback to **Phase 2**, when Rust interop (UniFFI / JNI) is already introduced for Loro CRDT. At that point, evaluate and integrate a vetted RustCrypto PAKE crate (e.g. `spake2` or a vetted CPace crate) under a dedicated spec proposal.

MVP pairing uses QR code scanning only (trusted device displays QR, new device scans — I-11, I-12).

## Consequences

- MVP stays 100% Kotlin + `libsodium` with no Rust build toolchain required for Android, Windows, or Linux builds.
- **Deviation from `Lirih-Plan.pdf` §08:** the 8-character pairing code moves from MVP / Phase 5 to Phase 2. Devices without a working camera cannot pair until Phase 2.
