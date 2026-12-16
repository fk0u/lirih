<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/banner-dark.svg">
    <img src="assets/banner.svg" alt="lirih: encrypted notes to yourself, on every device you own" width="100%">
  </picture>
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: AGPL-3.0" src="https://img.shields.io/badge/license-AGPL--3.0-5B3CC4"></a>
  <img alt="Status: pre-alpha" src="https://img.shields.io/badge/status-pre--alpha-9A4523">
  <img alt="Platforms" src="https://img.shields.io/badge/platforms-Android%20%C2%B7%20Desktop%20%C2%B7%20iOS%20soon-1E6A3F">
</p>

**Lirih** (Indonesian for *softly, almost a whisper*) replaces the habit of messaging yourself on WhatsApp. Jot a thought on your phone, see it on your laptop a second later, and nobody in between can read it. Not us, not the server, not whoever hosts it.

> **Status:** pre-alpha. The protocol spec and test vectors come first. Nothing here is audited yet, so don't trust it with anything you can't lose.

## Why

- **Fast like a chat.** One column, cursor in the input when you open the app, share sheet, widget, global hotkey on desktop.
- **End-to-end encrypted.** Every note is encrypted on your device with a random 256-bit vault key. Your PIN only unlocks the local copy.
- **Pair by QR, verify by eye.** The device you already trust shows the QR. The new one scans it. Both show the same 6-digit code, you hold to confirm.
- **The server can't add a spy device.** Your devices sign a hash-chained device log. Every client checks it.
- **Yours to run.** One `docker compose up` to self-host, or use the hosted sync.

## How it works

```
Device A ──┐                      ┌── Postgres  (signed, encrypted ops + device log)
Device B ──┼── lirih-server ──────┼── S3-compatible storage  (encrypted attachments)
Device C ──┘   (sees ciphertext)  └── WebSocket/SSE  ("new op" pings, no content)
```

| Piece | Choice |
| --- | --- |
| Crypto | libsodium: XChaCha20-Poly1305, secretstream, Ed25519, X25519, Argon2id, native libsodium KDF |
| Keys at rest | StrongBox/TEE (Android), DPAPI/libsecret (Desktop); Secure Enclave/Keychain in phase 2 |
| App | Kotlin Multiplatform + Compose Multiplatform with native Material 3 Expressive (Android, Windows, Linux; macOS/iOS in phase 2) |
| Local store | SQLDelight + SQLCipher + FTS5, search never leaves the device |
| Server | Hono 4 on Node 26 LTS, TypeScript strict, Kysely + Postgres 16, S3-compatible blobs |
| Sync | Per-device signed op logs, LWW + hybrid logical clocks (Loro CRDT later) |

The full design, threat model and roadmap live in [`docs/`](docs/) and [`spec/`](spec/).

## Threat model in one paragraph

Lirih protects your notes from a compromised or curious server, from stolen backups, and from someone who grabs your locked phone. It cannot protect a device that is already unlocked in someone else's hands or infected with malware, and it can't stop someone forcing you to open it. If you lose every device and your 24-word Recovery Key, your notes are gone. We say this up front on purpose.

## Self-host

```bash
git clone https://github.com/fk0u/lirih.git
cd lirih/deploy
cp .env.example .env   # set your domain and secrets
docker compose up -d   # server, postgres, minio, caddy (automatic TLS)
```

You need a domain pointing at the machine. Backups are a Postgres dump plus the MinIO bucket, and both only hold ciphertext. When you run a server for other people, you are the data controller for the metadata it keeps.

## Hosted

A ready-to-use sync service running the same image is planned: a free tier (about 1 GB, 3 devices) and a paid tier for more storage, more devices and bigger attachments.

## Repository layout

```
apps/lirih_app/        Compose Multiplatform app (MVI: composeApp, androidApp, desktopApp)
packages/lirih_core/   Pure Kotlin Multiplatform protocol + crypto, shared by the app and tests
server/                lirih-server (Hono 4, Node 26 LTS, TypeScript strict, Kysely)
spec/                  Protocol spec and golden test vectors
tools/vectorgen/       Deterministic golden-vector generator (Kotlin/JVM, test-only RNG)
deploy/                docker compose, Caddyfile, .env.example
docs/                  Plan, threat model, brand, ADRs
assets/                Logo, banner, social preview, design tokens
```

## Roadmap

- [x] Protocol spec v1 + golden test vectors
- [x] Malicious-server test suite (reorder, inject device, rollback)
- [x] lirih-server MVP: challenge auth, ops, device log, pairing relay, blobs
- [x] Android app: onboarding, notes, QR pairing, revoke, Recovery Key
- [x] Desktop app + WhatsApp text import *(8-character PAKE fallback deferred to Phase 2 per ADR-0002)*
- [x] Self-host compose + beta runbooks & UU PDP legal drafts
- [ ] iOS and macOS, share extension, widgets, 8-character PAKE fallback
- [ ] External security audit

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) first. Found a security issue? Please don't open a public issue; follow [SECURITY.md](SECURITY.md).

## License

[AGPL-3.0-only](LICENSE). If you run a modified Lirih server for other people, you must share your changes with them.
