# Lirih Protocol Specification — v1

- **Status:** Normative (Phase 1 — frozen upon merge with `spec/test-vectors/v1/`)
- **Protocol version (`v`):** `1`
- **Crypto suite (`suite`):** `1`
- **Payload schema (`schema`):** `1`

> Once merged alongside `spec/test-vectors/v1/`, this specification is law for the `v1` wire format. Any incompatible change MUST be proposed in `spec/proposals/NNNN-title.md` and MUST bump `v`, `suite`, or `schema` (Invariant I-19). Old decoders MUST NEVER be deleted.

---

## 1. Conventions and Terminology

The key words **MUST**, **MUST NOT**, **REQUIRED**, **SHALL**, **SHALL NOT**, **SHOULD**, **SHOULD NOT**, **RECOMMENDED**, **MAY**, and **OPTIONAL** in this document are to be interpreted as described in [RFC 2119](https://www.rfc-editor.org/rfc/rfc2119) and [RFC 8174](https://www.rfc-editor.org/rfc/rfc8174).

- All multi-byte integers are encoded in **big-endian** (network byte order) as unsigned integers unless explicitly noted (`u8`, `u16`, `u32`, `u64`).
- `‖` denotes byte-string concatenation.
- `UTF8(s)` denotes the UTF-8 byte encoding of ASCII/Unicode string `s` without a trailing NUL byte.
- `ZERO(n)` denotes `n` bytes of `0x00`.
- UUIDs (`vault_id`, `device_id`, `relay_id`, `challenge_id`) are encoded on the wire as **16 raw bytes** (big-endian RFC 4122 / RFC 9562 layout).
- All random bytes MUST come from libsodium's CSPRNG (`randombytes_buf`) on-device (I-1).
- All comparisons of secret values, MACs, or chain hashes MUST run in constant time (`sodium_memcmp`, I-3).
- Secret buffers in memory MUST be zeroed after use (`sodium_memzero`, I-5).

---

## 2. Version Axes and Forward Compatibility (I-19)

Lirih versions three independent axes:

1. **`v` (`u16`):** Op envelope and header wire structure. Visible to the server; the server enforces `v >= min_v`.
2. **`suite` (`u16`):** Cryptographic primitive suite. Visible to the server. Suite `1` is defined in §3.
3. **`schema` (`u16`):** Encrypted note/op payload structure inside the AEAD ciphertext. Invisible to the server.

### Unknown Version Handling

- If a client receives an op or device-log entry with `v > max_supported_v` or `suite > max_supported_suite`, it **MUST** store the raw record as-is and return `UnsupportedVersion` so the UI prompts the user to update. It **MUST NOT** treat an unknown future version as a tampering attack.
- A vault **MUST NOT** bump its active `v` or `suite` until every active device has announced `max_v` / `max_suite` in the device log (`announce_versions`).

---

## 3. Cryptographic Primitives and Domain Separation (Suite 1, I-3, ADR-0004)

Suite `1` uses exclusively high-level libsodium APIs:

| Role | libsodium Primitive | Parameters / Sizes |
|---|---|---|
| CSPRNG | `randombytes_buf` | Platform CSPRNG |
| AEAD | `crypto_aead_xchacha20poly1305_ietf` | 32-byte key, 24-byte random nonce, 16-byte tag |
| Attachment stream | `crypto_secretstream_xchacha20poly1305` | 32-byte key, 24-byte header, 17-byte tag/frame overhead |
| Signatures | `crypto_sign_ed25519` (detached) | 32-byte seed, 32-byte pk, 64-byte sk, 64-byte sig |
| Key exchange | `crypto_scalarmult_curve25519` (X25519) | 32-byte sk, 32-byte pk, 32-byte shared secret |
| Password KDF | `crypto_pwhash` (`ALG_ARGON2ID13`) | 16-byte random salt, 32-byte output, stored `opslimit`/`memlimit` |
| Hash | `crypto_generichash` (BLAKE2b-256) | 32-byte output, unkeyed |
| Keyed KDF | `crypto_generichash` (keyed BLAKE2b-256) | 32-byte key, 32-byte output (ADR-0004) |
| Padding | `sodium_pad` / `sodium_unpad` | ISO/IEC 7816-4 padding, block size `256` bytes |
| Constant-time compare | `sodium_memcmp` | Fixed-time byte equality |
| Memory zeroing | `sodium_memzero` | Best-effort wipe after use |

### Canonical KDF Construction (ADR-0004)

```text
KDF(key_32, label, context) =
    crypto_generichash(
        outlen = 32,
        in     = UTF8(label) ‖ 0x00 ‖ context,
        key    = key_32
    )
```

### Canonical Domain-Separated Hash Construction

```text
HASH(label, data) =
    crypto_generichash(
        outlen = 32,
        in     = UTF8(label) ‖ 0x00 ‖ data,
        key    = none
    )
```

### Registered Domain Labels (`v1`)

| Label | Used In |
|---|---|
| `"lirih/v1/luk"` | Local Unlock Key derivation (§4) |
| `"lirih/v1/item-key"` | Per-op AEAD key derivation (§5) |
| `"lirih/v1/op-hash"` | Per-device op chain hash (§5) |
| `"lirih/v1/device-log-hash"` | Device log chain hash (§6) |
| `"lirih/v1/device-ack"` | New device key-possession proof (§6) |
| `"lirih/v1/epoch-wrap"` | Per-device Vault Key epoch wrapping (§7) |
| `"lirih/v1/pairing-session"` | Pairing session AEAD key (§8) |
| `"lirih/v1/pairing-sas"` | 6-digit SAS derivation (§8) |
| `"lirih/v1/auth-challenge"` | Auth challenge signing transcript (§9) |
| `"lirih/v1/recovery-enc-key"` | Recovery blob AEAD key (§10) |
| `"lirih/v1/recovery-sign-key"` | Ed25519 recovery signing key seed (§10) |
| `"lirih/v1/recovery-blob"` | Recovery blob AEAD AAD prefix (§10) |

---

## 4. Key Hierarchy

1. **Device Wrapping Key (DWK):** Hardware-backed, non-exportable AES-256/P-256 key (Android StrongBox/TEE, iOS Secure Enclave, Desktop DPAPI/libsecret/Keychain; I-4). Wraps a 32-byte random `dwk_secret`.
2. **PIN Key:** `pin_key = Argon2id(pin_utf8, salt_16, opslimit, memlimit)` (32 bytes). Parameters `(alg, opslimit, memlimit, salt_16)` are stored alongside the wrapped key blob so parameters can be raised and re-wrapped silently. Default minimum interactive parameters: `opslimit >= 2`, `memlimit >= 67_108_864` (64 MiB).
3. **Local Unlock Key (LUK):**
   ```text
   luk = KDF(dwk_secret, "lirih/v1/luk", pin_key)
   ```
   Per ADR-0001, after PIN unlock the LUK MAY be wrapped with a second biometric-gated, per-use keystore key that is invalidated on device reboot, after 72 hours, or after 5 consecutive biometric failures.
4. **Device Identity Keys:** Generated randomly on-device (I-1):
   - Ed25519 signing keypair `(device_sign_pk, device_sign_sk)`
   - X25519 key-exchange keypair `(device_kex_pk, device_kex_sk)`
   Stored locally encrypted under `LUK`.
5. **Vault Key (epoch `N`):** 32-byte random key (`CSPRNG(32)`). **NEVER** derived from the PIN or any user secret (I-2). Rotated to a fresh 32-byte random key on every device revocation or suite upgrade (I-10).
6. **Item Key:** Derived on use per op from Vault Key epoch `N` (§5).
7. **File Key:** 32-byte random key per attachment, stored inside the encrypted op payload (§11).
8. **Recovery Key:** 32-byte random key (`CSPRNG(32)`), displayed to the user as a standard 24-word BIP39 English mnemonic (§10).

---

## 5. Op Wire Format and Verification (I-7, I-8, ADR-0006)

### 5.1 Fixed-Layout Binary Header (81 bytes)

| Offset | Size | Field | Type | Constraints |
|---:|---:|---|---|---|
| `0` | 2 | `v` | `u16` | `1` for v1 |
| `2` | 2 | `suite` | `u16` | `1` for suite 1 |
| `4` | 16 | `vault_id` | bytes | 16-byte raw UUID |
| `20` | 16 | `device_id` | bytes | 16-byte raw UUID |
| `36` | 8 | `seq` | `u64` | Strictly increasing starting at `1` (`last + 1`) |
| `44` | 32 | `prev_hash` | bytes | `ZERO(32)` for `seq == 1`; else `op_hash` of `seq - 1` |
| `76` | 4 | `epoch` | `u32` | Vault Key epoch (`>= 1`) |
| `80` | 1 | `kind` | `u8` | Op kind enum |

#### `kind` Enum

| Value | Name | Description |
|---:|---|---|
| `1` | `note_upsert` | Create or update a note (LWW fields + HLC) |
| `2` | `note_delete` | Tombstone deletion of a note |
| `3` | `snapshot` | Compaction snapshot |
| `4` | `attachment_ref` | Attachment metadata + 32-byte `file_key` |

### 5.2 Encryption and Signing

```text
item_key = KDF(vault_key_epoch_N, "lirih/v1/item-key", vault_id ‖ device_id ‖ u64_be(seq))
padded   = sodium_pad(payload_bytes, 256)
nonce    = CSPRNG(24)
body     = AEAD_XChaCha20Poly1305_Encrypt(key = item_key, nonce = nonce, pt = padded, ad = header)
sig      = Ed25519_Sign_Detached(sk = device_sign_sk, msg = header ‖ nonce ‖ body)
op_hash  = HASH("lirih/v1/op-hash", header ‖ nonce ‖ body ‖ sig)
```

### 5.3 Client Verification Order (Fail Closed)

Every client MUST execute these checks in order before accepting an op:

1. **Framing:** `header.len == 81`, `nonce.len == 24`, `sig.len == 64`, `body.len >= 272`, `(body.len - 16) % 256 == 0`. Otherwise reject with `InvalidEncoding`.
2. **Version check (I-19):** If `header.v > 1` or `header.suite > 1`, return `UnsupportedVersion` (store raw op, prompt update). If `header.v == 0` or `header.suite == 0`, reject with `InvalidEncoding`.
3. **Vault binding:** `header.vault_id` MUST equal the local `vault_id`. Otherwise reject with `CrossVaultSplice`.
4. **Device membership (I-9):** `header.device_id` MUST exist in the verified device log (`UnknownDevice`) and MUST NOT be revoked (`RevokedDevice`).
5. **Signature (I-7):** Verify `Ed25519_Verify_Detached(sig, header ‖ nonce ‖ body, device.sign_pub)`. Failure MUST reject with `TamperDetected`.
6. **Sequence monotonicity (I-8):** Let `expected_seq = last_seq + 1` (`1` if no prior ops for this device):
   - If `header.seq < expected_seq`: reject with `RollbackOrReplayDetected` (or `ForkDetected` if an op with the same `seq` already exists with a different `op_hash`).
   - If `header.seq > expected_seq`: reject with `SequenceGapDetected`.
7. **Hash chain (I-8):** `header.prev_hash` MUST equal `expected_prev_hash` (`ZERO(32)` if `seq == 1`, else previous `op_hash`) via `sodium_memcmp`. Failure MUST reject with `ChainBreakDetected`.
8. **Epoch validity (I-10):** `header.epoch` MUST be `>= last_epoch` for this device and MUST exist in the vault's known epochs for which this device is authorized. Failure MUST reject with `EpochMismatch`.
9. **Decrypt & unpad:** Derive `item_key`, AEAD-decrypt `body` with `ad = header`, then `sodium_unpad(256)`. Any failure MUST reject with `TamperDetected`.

Clients MUST NEVER silently skip or auto-repair any error from steps 3–9; all failures MUST be surfaced to the user (I-8).

---

## 6. Device Log and Membership Rules (I-9)

The device log is an append-only, hash-chained ledger per vault. All trusted devices are equal peers; there is no primary device.

### 6.1 Canonical Entry Binary Layout

```text
entry =
    u16_be(v)                ‖  // offset 0,  2B (1)
    u16_be(suite)            ‖  // offset 2,  2B (1)
    vault_id                 ‖  // offset 4,  16B
    u64_be(idx)              ‖  // offset 20, 8B (starts at 0, strictly +1)
    prev_hash                ‖  // offset 28, 32B (ZERO(32) for idx == 0)
    u64_be(timestamp_ms)     ‖  // offset 60, 8B (UTC epoch millis)
    actor_device_id          ‖  // offset 68, 16B (signing device; ZERO(16) for recovery)
    u8(entry_type)           ‖  // offset 84, 1B
    u32_be(payload.len)      ‖  // offset 85, 4B
    payload                     // offset 89, payload.len bytes
```

```text
sig        = Ed25519_Sign_Detached(signing_sk, entry)
entry_hash = HASH("lirih/v1/device-log-hash", entry ‖ sig)
```

### 6.2 Entry Types and Payloads

All `enc_device_name` fields are `nonce (24B) ‖ AEAD(vault_key_epoch, nonce, utf8_name, AAD = "lirih/v1/device-name" ‖ 0x00 ‖ vault_id ‖ device_id)` so the server never learns device names (I-16).

1. **`1 = genesis`** (`idx == 0`, `prev_hash == ZERO(32)`, `actor_device_id == device_id`, signed by `device_sign_sk`):
   ```text
   device_id (16B) ‖ sign_pub (32B) ‖ kex_pub (32B) ‖ recovery_sign_pub (32B)
   ‖ u16_be(max_v) ‖ u16_be(max_suite) ‖ u16_be(enc_name.len) ‖ enc_name
   ```
   Establishes epoch `1`, registers `recovery_sign_pub` (ADR-0005), and marks `device_id` `active` (no probation for genesis device).

2. **`2 = add_device`** (signed by active, non-probation `actor_device_id`):
   ```text
   new_device_id (16B) ‖ new_sign_pub (32B) ‖ new_kex_pub (32B)
   ‖ u64_be(probation_until_ms) ‖ u16_be(max_v) ‖ u16_be(max_suite)
   ‖ new_device_ack_sig (64B) ‖ u16_be(enc_name.len) ‖ enc_name
   ```
   - `probation_until_ms` MUST be `>= entry.timestamp_ms + 86_400_000` (24 hours, I-9).
   - `new_device_ack_sig` MUST verify under `new_sign_pub` over:
     `HASH("lirih/v1/device-ack", vault_id ‖ u64_be(idx) ‖ new_device_id ‖ new_sign_pub ‖ new_kex_pub)`.
   - `new_device_id` MUST NOT already exist in the log.

3. **`3 = revoke_device`** (signed by active, non-probation `actor_device_id`, I-9, I-10):
   ```text
   target_device_id (16B) ‖ u32_be(new_epoch) ‖ u16_be(wrapped_count)
   ‖ [ recipient_device_id (16B) ‖ nonce (24B) ‖ wrapped_vault_key (48B) ] * wrapped_count
   ```
   - `target_device_id` MUST currently be active or in probation.
   - `new_epoch` MUST equal `current_epoch + 1`.
   - `wrapped_count` MUST cover every remaining non-revoked device (including `actor_device_id`), and MUST NOT include `target_device_id`.

4. **`4 = rotate_epoch`** (signed by active, non-probation `actor_device_id`):
   ```text
   u32_be(new_epoch) ‖ u16_be(wrapped_count)
   ‖ [ recipient_device_id (16B) ‖ nonce (24B) ‖ wrapped_vault_key (48B) ] * wrapped_count
   ```
   - `new_epoch` MUST equal `current_epoch + 1`.
   - `wrapped_count` MUST cover every active/probation device.

5. **`5 = announce_versions`** (signed by any active/probation `actor_device_id`):
   ```text
   u16_be(max_v) ‖ u16_be(max_suite)
   ```

6. **`6 = recovery`** (signed by the currently registered `recovery_sign_sk`, ADR-0005; `actor_device_id == ZERO(16)`):
   ```text
   new_device_id (16B) ‖ new_sign_pub (32B) ‖ new_kex_pub (32B)
   ‖ u32_be(new_epoch) ‖ new_recovery_sign_pub (32B)
   ‖ u16_be(max_v) ‖ u16_be(max_suite) ‖ u16_be(enc_name.len) ‖ enc_name
   ```
   - `new_epoch` MUST equal `current_epoch + 1`.
   - Revokes all previously active/probation devices and sets `new_device_id` as the sole `active` device.

### 6.3 Probation Enforcement (I-9)

A device added via `add_device` is in **probation** while `entry.timestamp_ms < device.probation_until_ms`. While in probation, any `add_device`, `revoke_device`, or `rotate_epoch` signed by that device MUST be rejected with `ProbationViolation`.

---

## 7. Epoch Rotation and Key Wrapping (I-10)

When `actor` (with X25519 keypair `actor_kex_sk`/`actor_kex_pk`) wraps `new_vault_key` (32 bytes) for `recipient` (with `recipient_kex_pub`) at `new_epoch`:

```text
shared   = X25519(actor_kex_sk, recipient_kex_pub)
wrap_key = KDF(shared, "lirih/v1/epoch-wrap", vault_id ‖ u32_be(new_epoch) ‖ actor_device_id ‖ recipient_device_id)
nonce    = CSPRNG(24)
aad      = vault_id ‖ u32_be(new_epoch) ‖ recipient_device_id
wrapped  = AEAD_XChaCha20Poly1305_Encrypt(key = wrap_key, nonce = nonce, pt = new_vault_key, ad = aad)
```

`wrapped` is `32 + 16 = 48` bytes. `recipient` unwraps using `X25519(recipient_kex_sk, actor_kex_pub)`. All-zero X25519 shared secrets MUST be rejected (`TamperDetected`).

---

## 8. Device Pairing Protocol (QR, I-11, I-12)

The already-trusted device (**A**) displays the QR; the new device (**B**) scans it. Pairing starts only from inside the app menu; deep links and browser links are rejected (I-11).

### 8.1 QR Payload (74 bytes, Base64URL without padding)

```text
qr_payload =
    u16_be(v)                ‖  // 2B (1)
    relay_id                 ‖  // 16B random UUID
    a_eph_pub                ‖  // 32B ephemeral X25519 public key
    pairing_secret           ‖  // 16B (128-bit) one-time CSPRNG secret
    u64_be(expires_at_ms)       // 8B (created_at + 90_000 ms)
```

If `now_ms > expires_at_ms`, B MUST reject the QR as expired.

### 8.2 Session Key and 6-Digit SAS

1. B generates ephemeral X25519 keypair `(b_eph_sk, b_eph_pk)` and its permanent device identity keys `(b_sign_pk, b_sign_sk)` and `(b_kex_pk, b_kex_sk)`.
2. Both A and B compute:
   ```text
   ecdh        = X25519(my_eph_sk, peer_eph_pub)
   session_key = KDF(ecdh, "lirih/v1/pairing-session", relay_id ‖ pairing_secret ‖ a_eph_pub ‖ b_eph_pub)
   ```
3. B sends `b_eph_pub ‖ nonce (24B) ‖ AEAD(session_key, nonce, b_device_id ‖ b_sign_pub ‖ b_kex_pub ‖ u16_be(max_v) ‖ u16_be(max_suite), AAD = relay_id ‖ a_eph_pub ‖ b_eph_pub)` through the relay.
4. Both A and B compute the 6-digit Short Authentication String (SAS):
   ```text
   sas_digest = KDF(session_key, "lirih/v1/pairing-sas", relay_id ‖ a_eph_pub ‖ b_eph_pub ‖ b_sign_pub ‖ b_kex_pub)
   sas_number = u32_be(sas_digest[0..3]) mod 1_000_000
   sas_string = zero_pad_6(sas_number)   // e.g. "482917"
   ```
5. User compares SAS on both screens and holds Confirm for 1.5 s (I-12).
6. A sends the provisioning package encrypted under `session_key` (`vault_id ‖ current_epoch ‖ vault_key ‖ device_log_idx ‖ device_log_head_hash`), relay forwards and immediately deletes the channel.
7. B signs its `device-ack` signature (§6.2) and A appends `add_device` to the device log.

*(8-character PAKE fallback deferred to Phase 2 per ADR-0002.)*

---

## 9. Authentication Challenge Protocol (§6.4)

1. Device requests a challenge from the server for `(vault_id, device_id)`.
2. Server responds with `{ challenge_id (16B), nonce (32B), issued_at_ms (u64), expires_at_ms (u64) }`.
3. Device signs the canonical transcript with `device_sign_sk`:
   ```text
   transcript =
       UTF8("lirih/v1/auth-challenge") ‖ 0x00 ‖
       vault_id (16B) ‖ device_id (16B) ‖ challenge_id (16B) ‖
       nonce (32B) ‖ u64_be(issued_at_ms) ‖ u64_be(expires_at_ms)
   sig = Ed25519_Sign_Detached(device_sign_sk, transcript)
   ```
4. Server verifies `sig` against `devices.sign_pub`, checks device status is `active` or `probation` (never `stale` or `revoked`), checks `now <= expires_at_ms`, marks `challenge_id` consumed (single-use), and issues a short-lived device-scoped JWT (`JWT_TTL_SECONDS`, default `900`).

---

## 10. Recovery Key, Recovery Blob, and Full-Loss Reset (ADR-0005)

### 10.1 Recovery Key & Derived Keys

- `recovery_key` is 32 random bytes (`CSPRNG(32)`), formatted as a 24-word BIP39 English mnemonic (256-bit entropy + 8-bit SHA-256 checksum).
- Derived keys per `vault_id`:
  ```text
  recovery_enc_key   = KDF(recovery_key, "lirih/v1/recovery-enc-key", vault_id)
  recovery_sign_seed = KDF(recovery_key, "lirih/v1/recovery-sign-key", vault_id)
  (recovery_sign_pk, recovery_sign_sk) = Ed25519_Keypair_From_Seed(recovery_sign_seed)
  ```

### 10.2 Recovery Blob Format

```text
plaintext = u32_be(epoch) ‖ vault_key (32B) ‖ u64_be(log_idx) ‖ log_head_hash (32B)  // 76 bytes
aad       = UTF8("lirih/v1/recovery-blob") ‖ 0x00 ‖ vault_id (16B)
nonce     = CSPRNG(24)
ct        = AEAD_XChaCha20Poly1305_Encrypt(recovery_enc_key, nonce, plaintext, aad)  // 92 bytes
blob      = u16_be(v) ‖ u16_be(suite) ‖ nonce (24B) ‖ ct (92B)                       // 120 bytes
```

### 10.3 Full-Loss Reset

When all trusted devices are lost, the user enters their 24-word Recovery Key on a new device. The new device derives `recovery_enc_key` and `recovery_sign_sk`, decrypts `recovery_blob`, generates a new device identity and new `epoch + 1` Vault Key, and signs a `recovery` device-log entry (§6.2) with `recovery_sign_sk`. The server verifies this signature against the stored `recovery_sign_pub` before accepting the reset.

---

## 11. Attachments and Size Bucketing (I-3, I-16)

1. Clients **MUST** strip EXIF metadata from images before encryption (I-16).
2. Each attachment gets a fresh 32-byte random `file_key` stored inside an encrypted `attachment_ref` op.
3. Plaintext bytes are framed and encrypted with `crypto_secretstream_xchacha20poly1305`:
   - Plaintext chunk size: `65_536` bytes (64 KiB).
   - Output format: `header (24B) ‖ chunk_0 ‖ chunk_1 ‖ ... ‖ chunk_final` where each non-final chunk uses `TAG_MESSAGE` and the final chunk uses `TAG_FINAL`.
   - Any truncated, reordered, duplicated, or trailing chunk MUST fail decryption (`TamperDetected`).
4. **Size Bucketing (I-16):** Before streaming, plaintext is padded with a trailing zero-pad section (prefixed by `u64_be(original_length)` at offset 0 of the stream plaintext) so the total stream plaintext equals the smallest bucket `>= original_length + 8`:

| Bucket | Plaintext Bucket Size |
|---:|---:|
| 1 | `4_096` (4 KiB) |
| 2 | `16_384` (16 KiB) |
| 3 | `65_536` (64 KiB) |
| 4 | `262_144` (256 KiB) |
| 5 | `1_048_576` (1 MiB) |
| 6 | `4_194_304` (4 MiB) |
| 7 | `16_777_216` (16 MiB) |
| 8 | `26_214_400` (25 MiB — MVP maximum) |

Attachments larger than `26_214_400 - 8` bytes MUST be rejected in MVP (`AttachmentTooLarge`).

---

## 12. Hybrid Logical Clock (HLC)

An HLC timestamp is a 28-byte canonical structure:

```text
hlc = u64_be(physical_ms) ‖ u32_be(logical) ‖ device_id (16B)
```

- **Total ordering:** Compare `physical_ms` ascending, then `logical` ascending, then `device_id` unsigned byte-lexicographically.
- **Local tick (`now_ms`):**
  - If `now_ms > local.physical_ms`: `(now_ms, 0, self_id)`.
  - Else: `(local.physical_ms, local.logical + 1, self_id)`.
- **Remote receive (`remote`, `now_ms`):**
  - Reject if `remote.physical_ms > now_ms + 60_000` (`ClockDriftExceeded`).
  - Let `pt = max(local.physical_ms, remote.physical_ms, now_ms)`.
  - If `pt == local.physical_ms && pt == remote.physical_ms`: `l = max(local.logical, remote.logical) + 1`.
  - Else if `pt == local.physical_ms`: `l = local.logical + 1`.
  - Else if `pt == remote.physical_ms`: `l = remote.logical + 1`.
  - Else: `l = 0`.
  - Return `(pt, l, self_id)`.

---

## 13. Golden Test Vectors

Frozen golden vectors for `v1` live in `spec/test-vectors/v1/*.json`, generated deterministically by `tools/vectorgen/` using a test-only RNG seam (I-1). Both Kotlin (`packages/lirih_core`) and TypeScript (`server/`) MUST pass the relevant vectors in CI (`ci-vectors.yml`).
