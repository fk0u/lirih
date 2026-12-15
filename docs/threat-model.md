# Lirih Threat Model

> Synchronized with `docs/Lirih-Plan.pdf` (v0.1, §02) and `docs/MASTER_PROMPT.md` (§4, §5).

## Protected Assets

1. **Note contents and metadata** (body text, titles, tags, timestamps, links, local search index).
2. **Attachments** (photos and future media blobs).
3. **Key material** (Vault Key across epochs, Device identity keys, Local Unlock Key, Recovery Key).
4. **Trusted device roster** (the hash-chained, device-signed device log).

## Three Findings That Shaped the Design

1. **Adding a rogue device is cheaper than breaking crypto.** Russia-linked threat actors hijacked Signal accounts simply by tricking victims into scanning a QR code (Google Threat Intelligence, Feb 2025). Therefore, **the already-trusted device shows the QR** and the new device scans it—never the reverse (I-11).
2. **PINs are only strong when hardware enforces rate limits.** Software-only rate limits can be bypassed on rooted devices, whereas hardware-backed keystores (Secure Enclave / StrongBox) enforce escalating lockouts (e.g. up to 8 hours by attempt 9). A 6-digit PIN only has $10^6$ combinations, so the Vault Key is never derived from the PIN (I-2, I-4).
3. **Multi-device metadata leaks.** In WhatsApp, anyone who knows a phone number can observe the linked-device count (Beery, WOOT 2024). Lirih has no phone numbers or emails, and the device roster is never readable by another account (I-16).

## Attack Matrix (15 Threats)

| # | Attack | Mitigation | Residual Risk |
|---|---|---|---|
| 1 | **Stolen locked phone** | Local keys wrapped by OS-authenticated hardware key (StrongBox/TEE, Secure Enclave; DPAPI/libsecret/Keychain on desktop); local DB encrypted with SQLCipher (I-4). | Forensic exploits on unpatched OS/hardware. |
| 2 | **Snatched unlocked phone** | Separate app lock, configurable auto-lock (immediate / 1 / 5 min), mandatory re-auth for export, add device, revoke, and viewing Recovery Key. | If the app is currently unlocked, visible contents can be read. |
| 3 | **Offline PIN brute force** | 256-bit random Vault Key (never PIN-derived, I-2); PIN (Argon2id) mixed with a hardware-gated DWK secret (I-4); optional alphanumeric passphrase. | Rooted phone without OS-auth-gated hardware key: a 6-digit PIN can be cracked within days. |
| 4 | **Compromised server / malicious operator** | Server stores only ciphertext + signatures + minimal routing header (I-6); ops are signed and hash-chained with strict `seq = last + 1` (I-7, I-8). | Server can still withhold or delete data (detectable, not preventable). |
| 5 | **Server injects a spy device** | Device log is hash-chained and every entry is signed by an already-trusted device; all clients verify the log before accepting ops (I-9). | None, provided the client binary is authentic. |
| 6 | **QR phishing (Signal 2025 style)** | Trusted device displays the QR; new device scans. Pairing only starts from the in-app menu; deep links and browser links are rejected (I-11). | Social engineering the user into sending a screenshot of their QR (mitigated by `FLAG_SECURE` and explicit warning copy, I-12). |
| 7 | **MITM during pairing** | 128-bit one-time `pairing_secret` delivered out-of-band via QR + 6-digit SAS compared on both screens with 1.5 s hold-to-confirm (I-12). | User blindly approves without comparing SAS. |
| 8 | **Photographed or replayed QR** | 90-second expiry, single-use relay channel (second join aborts pairing), screenshot protection on the QR screen (I-12). | Attacker must act within 90 s before the legitimate device and remains visible in the device log + alert banner. |
| 9 | **Malware / screen recorder** | `FLAG_SECURE` on by default, screen-recording detection where supported, minimal OS permissions (I-17). | **High:** a compromised endpoint defeats any E2EE. |
| 10 | **Cloud backup leaks keys** | Hardware-backed keys are non-exportable and excluded from backup; local DB and wrapped keys are excluded from OS cloud backups (I-4, I-17). | Plaintext exports the user manually creates and uploads. |
| 11 | **Metadata exposure** | Random account ID (no phone/email), 256-byte op padding, bucketed attachment sizes, encrypted device names, EXIF stripped, on-device link previews and search (I-7, I-16). | Server observes access timestamps, IP addresses (retained ~7 days for abuse prevention), and device count. |
| 12 | **Lost device later revoked** | Revoke rotates to a new Vault Key epoch wrapped to remaining devices' X25519 keys; server rejects the revoked device's token and ops (I-10). | Data already synced to the lost device remains on that device (stated honestly in UI). |
| 13 | **Supply chain / web client** | No web client in MVP (a compromised server can serve malicious JS); pinned dependencies (I-20); signed builds; reproducible builds in Phase 3. | Compromised build toolchain or upstream dependency. |
| 14 | **Coercion (forced unlock)** | No honest cryptographic defense exists. | **High:** never claim otherwise. |
| 15 | **Custom crypto bugs** | High-level libsodium APIs only (I-3), frozen cross-language golden test vectors (I-19), malicious-server test suite, external security audit before public launch. | Protocol logic bugs. |

## Accepted Residual Risks

Lirih explicitly documents—and never claims to solve—the following limits:

- **Unlocked device in an attacker's hands** or **malware/keyloggers/screen recorders** on an owned endpoint.
- **Physical or legal coercion** forcing the user to unlock a device.
- **Server availability attacks:** a malicious server can withhold or delete ciphertext; clients detect tampering/omission on existing chains, not total refusal to serve.
- **Social engineering** of the user (e.g., reading out the 24-word Recovery Key or ignoring SAS verification).
- **Permanent data loss:** losing every trusted device *and* the 24-word Recovery Key makes recovery impossible. Onboarding states this clearly.
