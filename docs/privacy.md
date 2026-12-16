# Lirih Privacy Policy (Draft)

> **DRAFT — NOT LEGAL ADVICE. REQUIRES LEGAL REVIEW BEFORE PUBLIC RELEASE.**
>
> Prepared with reference to Indonesia's **UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (UU PDP)** (`docs/Lirih-Plan.pdf` §14).

## 1. What We Never See (End-to-End Encryption)

Lirih encrypts your notes, titles, tags, search index, device names, and attachments on your device using a random 256-bit Vault Key before anything is sent to the sync server. We cannot read, search, or decrypt your notes, and we cannot recover them if you lose every trusted device and your 24-word Recovery Key.

## 2. Personal Data Processed by Hosted Sync (Pasal 20 & Pasal 28)

Even with end-to-end encryption, operating the hosted sync service requires processing limited metadata:

- **Account & device metadata:** random `vault_id`, random `device_id`, public cryptographic keys (`sign_pub`, `kex_pub`, `recovery_sign_pub`), device status, protocol version (`v`/`suite`), and last-seen timestamp. **No phone number or email is required to create a vault.**
- **Network metadata:** IP address retained for up to **7 days** solely for abuse prevention and rate limiting, then dropped. Request bodies are never logged.
- **Storage & billing metadata:** bucketed attachment storage usage (`used_bytes` / `quota_bytes`) and subscription status (if on a paid plan).

**Lawful basis (Pasal 20):** Performance of the sync service contract requested by you; explicit consent for optional features (crash reporting, cross-border transfer if applicable).
**Purpose limitation (Pasal 28):** Metadata is used strictly for encrypted sync, abuse prevention, and quota/billing enforcement. We do not sell data or run in-app analytics in MVP.

## 3. Optional Crash Reports (Pasal 9 — Withdrawal of Consent)

Crash reporting is **opt-in and off by default**. When enabled, reports are saved locally first and shown to you (**View / Send / Don't**) before transmission. Reports are scrubbed by a strict allowlist (stack trace without variable values, app version, OS, device model, `v`/`suite`) and sent only to a self-hosted GlitchTip/Sentry instance. You may withdraw consent at any time in Settings.

## 4. Deletion & Right to End Processing (Pasal 8, 43, 44)

You may delete your vault at any time from Settings (requires typing `HAPUS` + biometric/PIN). All device tokens are revoked immediately. After a **7-day cancellable grace period**, all database rows and encrypted storage objects are permanently deleted, and online devices wipe their local database and keys. Ciphertext in encrypted backups expires automatically according to the backup retention window *(specify exact days before launch)*.

## 5. Security, Accountability & Breach Notification (Pasal 36, 46, 47)

We protect metadata and ciphertext with TLS, strict server isolation, and end-to-end encryption. In the event of a personal data protection failure, we will notify affected users (via status page, in-app notice, and optional contact email) and the supervisory authority within **3×24 hours** per Pasal 46.

## 6. Server Location & Cross-Border Transfer (Pasal 56)

Hosted server region: *[TBD before Phase 6 hosted beta launch]*. If hosted servers are located outside Indonesia, explicit cross-border transfer consent will be obtained during vault creation in accordance with Pasal 56.

## 7. Self-Hosted Instances

If you connect the Lirih app to a self-hosted server, the operator of that server—not Lirih—is the data controller.

## 8. Privacy Contact (Pasal 53)

Privacy inquiries: *[privacy@domain-tbd]*
