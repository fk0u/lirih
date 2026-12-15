# ADR-0006: Fixed-Layout Binary Encoding for Op Headers

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-7, I-19

## Context

Every op carries a plaintext header `{v, suite, vault_id, device_id, seq, prev_hash, epoch, kind}` that serves as both the AEAD associated data (AAD) and part of the Ed25519 signature input (`header ‖ nonce ‖ body`). Both Kotlin (`lirih_core`) and TypeScript (`lirih-server`) must parse and serialize headers identically byte-for-byte.

## Decision

Encode op headers using a **fixed-layout binary format**:

- Big-endian unsigned integers for `v`, `suite`, `seq`, `epoch`, and `kind`.
- Fixed 16-byte raw UUIDs for `vault_id` and `device_id`.
- Fixed 32-byte BLAKE2b digest for `prev_hash`.
- Explicit length prefixes if any variable-length field is ever introduced in a future `v`.

## Consequences

- Zero canonicalization ambiguity (unlike JSON or non-strict CBOR).
- Zero external serialization library needed on the wire boundary.
- Trivial to specify exact byte offsets in `spec/protocol.md` and validate byte parity with golden vectors across Kotlin and TypeScript.
