# Lirih Terms of Service (Draft)

> **DRAFT — NOT LEGAL ADVICE. REQUIRES LEGAL REVIEW BEFORE PUBLIC RELEASE.**

## 1. Service Description & Honest Security Limits

Lirih provides end-to-end encrypted "notes to self" software (open source under **AGPL-3.0-only**) and an optional hosted sync service.

- **No key recovery by us:** Your Vault Key is generated randomly on your device and never shared with us in plaintext. If you lose all trusted devices **and** your 24-word Recovery Key, your data is permanently unrecoverable.
- **Endpoint limits:** Encryption protects data in transit and on the server/backups. It cannot protect an unlocked device in someone else's hands, malware on your device, or coercion.

## 2. Plans, Quotas, and Self-Hosting

- **Self-host:** Free and unlimited under AGPL-3.0-only. If you run a modified `lirih-server` for other people over a network, you must make your modified source code available to them under AGPL-3.0-only.
- **Hosted Free Tier:** ~1 GB attachment storage, up to 3 active devices, up to 25 MB per attachment in MVP (50 MB target).
- **Hosted Paid Tier:** Expanded storage, device count, and attachment limits *(pricing TBD before paid launch)*.
- **Over-quota behavior:** Exceeding storage quota blocks new attachment uploads only. Reading existing notes and adding text notes continue to work, and **your data is never deleted solely because you are over quota**.

## 3. Inactive Free Vaults & Stale Devices

- Devices offline for **90 days** trigger a warning on your other devices; at **180 days** they are marked `stale`, their tokens are invalidated, and the next active device automatically revokes them and rotates the Vault Key epoch.
- **Free hosted vaults with no active device for 12 consecutive months** may be permanently deleted after notice. Paid vaults remain active while a subscription is in good standing.

## 4. Acceptable Use

You must not abuse the sync API, pairing relay, or blob storage for denial-of-service, unauthorized hosting, or unlawful distribution.
