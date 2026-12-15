# Lirih Protocol Specification

- **Status:** Draft skeleton (Phase 0) — **NOT FROZEN**
- **Protocol version (`v`):** `1`
- **Crypto suite (`suite`):** `1`
- **Target freeze:** Phase 1 (alongside `spec/test-vectors/v1/`)

> Once `v1` is frozen and its golden vectors are merged under `spec/test-vectors/v1/`, this specification becomes normative for the wire format. Any change requires a written proposal under `spec/proposals/NNNN-title.md` and a version bump (`v`, `suite`, or `schema`) per invariant I-19.

---

## 1. Conventions and Terminology

The key words **MUST**, **MUST NOT**, **REQUIRED**, **SHALL**, **SHALL NOT**, **SHOULD**, **SHOULD NOT**, **RECOMMENDED**, **MAY**, and **OPTIONAL** in this document are to be interpreted as described in [RFC 2119](https://www.rfc-editor.org/rfc/rfc2119) and [RFC 8174](https://www.rfc-editor.org/rfc/rfc8174).

- All multi-byte integers are encoded in **big-endian** (network byte order) unless explicitly stated otherwise.
- `‖` denotes byte-string concatenation.
- All cryptographic primitives are restricted to libsodium high-level APIs (Invariant I-3).
- Secret comparisons MUST execute in constant time (`sodium_memcmp`).

## 2. Version Axes and Forward Compatibility (I-19)

- `v` (uint16): Op envelope and header wire format (server-visible; server enforces `min_v`).
- `suite` (uint16): Cryptographic suite identifier (`1` = XChaCha20-Poly1305, secretstream, Ed25519, X25519, Argon2id, BLAKE2b / libsodium KDF).
- `schema` (uint16): Encrypted note/op payload schema (invisible to server).
- Unknown version handling rules: store as-is, do not treat as an attack, prompt user to update.

*(Normative details to be specified in Phase 1.)*

## 3. Cryptographic Primitives and Domain Separation (Suite 1)

- AEAD: `crypto_aead_xchacha20poly1305_ietf` (192-bit random nonce).
- Attachment streaming: `crypto_secretstream_xchacha20poly1305`.
- Signatures: Ed25519 (`crypto_sign_detached` / `crypto_sign_verify_detached`).
- Key exchange: X25519 (`crypto_box` / `crypto_scalarmult` + KDF).
- Password hashing: Argon2id (`crypto_pwhash`) with stored parameters for silent re-wrapping.
- Hashing: BLAKE2b (`crypto_generichash`, 32-byte digest).
- KDF: libsodium native KDF (`crypto_kdf_derive_from_key` / keyed BLAKE2b — exact binding confirmed in ADR-0004) with domain-separated, versioned labels (e.g. `"lirih/v1/item-key"`).
- Padding: `sodium_pad` / `sodium_unpad` with block size `256` bytes.

*(Normative parameters, key lengths, and exact domain labels to be specified in Phase 1.)*

## 4. Key Hierarchy

- Device Wrapping Key (DWK) — hardware-backed, non-exportable, OS-auth gated (I-4).
- Biometric Daily-Unlock Wrapping Key — second keystore key for daily unlock, invalidated on reboot / 72 h / 5 failures (ADR-0001).
- PIN Key & Local Unlock Key (LUK).
- Device Identity Keys (Ed25519 signing + X25519 key exchange).
- Vault Key (epoch `N`, 256-bit random, never derived from PIN — I-2).
- Item Key (derived per item/op from Vault Key epoch `N`).
- File Key (256-bit random per attachment, stored inside encrypted op).
- Recovery Key (256-bit random, 24-word BIP39) + derived Ed25519 Recovery Signing Key (ADR-0005).

*(Normative derivation equations to be specified in Phase 1.)*

## 5. Op Wire Format and Verification

- Fixed-layout binary header (ADR-0006): `{v, suite, vault_id, device_id, seq, prev_hash, epoch, kind}`.
- AEAD encryption: `body = AEAD_Encrypt(item_key, nonce, pad256(payload), AAD = header)`.
- Signature: `sig = Ed25519_Sign(device_sk, header ‖ nonce ‖ body)`.
- Per-device chain rules (`seq = last + 1`, `prev_hash = BLAKE2b(prev_op)`), rejection semantics, and typed verification errors (I-7, I-8).

*(Exact byte offsets, field sizes, and `kind` enum to be specified in Phase 1.)*

## 6. Device Log and Membership Rules

- Hash-chained, device-signed append-only log (`idx`, `entry`, `sig`, `prev_hash`).
- Entry types: `genesis`, `add_device`, `revoke_device`, `rotate_epoch`, `announce_versions`, `recovery`.
- Probation rules (24-hour probation for newly paired devices: cannot revoke or rotate Recovery Key — I-9).
- Peer model: no primary device.

*(Binary encoding and state-machine verification rules to be specified in Phase 1.)*

## 7. Epoch Rotation and Device Revocation

- Revocation flow, new Vault Key epoch generation, per-remaining-device X25519 key wrapping, server token invalidation, and stale-device auto-revocation after 180 days (I-10).

*(Normative wire messages to be specified in Phase 1.)*

## 8. Device Pairing Protocol

- QR-based pairing (9-step flow: trusted device displays QR, new device scans — I-11, I-12).
- QR payload format (`relay_id`, `A_eph_pub`, `pairing_secret`, 90 s expiry).
- Relay message framing (max 5 messages, single-use abort on concurrent join).
- 6-digit SAS derivation and confirmation rules.
- Provisioning package and one-time history archive format.
- *(8-character PAKE code fallback deferred to Phase 2 per ADR-0002.)*

*(Normative transcript hashing and message layouts to be specified in Phase 1.)*

## 9. Authentication Challenge Protocol

- Challenge request, canonical signing transcript, Ed25519 verification, and short-lived device-scoped JWT (`JWT_TTL_SECONDS`, default 900 s).

*(Normative transcript format to be specified in Phase 1.)*

## 10. Recovery Blob and Full-Loss Reset

- Encrypted recovery blob format: `Enc(RecoveryKey, latest Vault Key + device log head)`.
- Signed full-loss reset using the derived Ed25519 Recovery Signing Key (ADR-0005).

*(Normative format to be specified in Phase 1.)*

## 11. Attachments and Size Bucketing

- EXIF stripping requirement (client-side, pre-encryption — I-16).
- `crypto_secretstream_xchacha20poly1305` chunking and framing.
- Size-bucketing table to reduce metadata leakage.

*(Normative bucket sizes and chunk limits to be specified in Phase 1.)*

## 12. Hybrid Logical Clock (HLC) and Conflict Resolution

- HLC structure (`physical_ms`, `logical`, `device_id`), monotonic update rules, max drift bounds, and per-field LWW with tombstones.

*(Normative encoding and comparison rules to be specified in Phase 1.)*

## 13. Test Vectors

- Frozen JSON vectors live in `spec/test-vectors/v1/`.
- Generated deterministically by `tools/vectorgen/` using a test-only RNG seam (I-1).
- Consumed by both Kotlin (`packages/lirih_core`) and TypeScript (`server/`) CI suites.
