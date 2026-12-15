# Runbook: Security Incident Response & UU PDP 3×24h Breach Notice

> **Note:** This operational runbook supports compliance with **UU PDP No. 27 Tahun 2022 Pasal 46** (maximum 3×24 hours notification to affected data subjects and the supervisory authority). It is not legal advice; have legal counsel review before public hosted launch.

## 1. Severity & Scope Assessment (Hour 0–4)

1. **Contain immediately:**
   - Rotate `JWT_SECRET` (invalidates all active short-lived device tokens).
   - Rotate database and S3/MinIO credentials.
   - Isolate compromised host/container and preserve forensic logs (remembering request bodies are never logged).
2. **Determine what was exposed:**
   - Because Lirih is end-to-end encrypted, a database or storage breach exposes **ciphertext + metadata** (`vault_id`, `device_id`, timestamps, IP logs within the 7-day window, bucketed storage sizes)—never plaintext note content or Vault Keys.
   - If the compromised server attempted to inject a rogue device or tamper/reorder ops, clients detect and warn automatically (I-6, I-8, I-9).

## 2. Mandatory Notification Timeline (Max 3×24 Hours — Pasal 46)

Within **72 hours (3×24 hours)** of becoming aware of a personal-data protection failure:

1. **Publish status page update** (hosted independently from the sync server, e.g. static status page on a separate provider).
2. **Publish in-app security notice banner** (via signed status endpoint) so users without an email address on file still receive timely notice.
3. **Notify optional contact emails** (if the user opted in for billing/security contact) and the **Data Protection Supervisory Authority (Lembaga Pelindungan Data Pribadi)** with:
   - What personal data/metadata was affected,
   - When and how the incident occurred,
   - Containment and remediation actions taken, and steps users should take.

## 3. Status Page Plan (Hosted Beta)

- Host a lightweight static status page on an independent domain/provider from `lirih-server`.
- Monitor `/healthz`, Postgres connectivity, S3 presign health, and TLS certificate expiry every 60 seconds.
- Never publish user IDs, vault IDs, or IP addresses in incident postmortems.
