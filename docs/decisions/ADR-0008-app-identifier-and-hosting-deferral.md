# ADR-0008: App Identifier, Domain Placeholder, and Deferred Hosted Region

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** None (product / deployment configuration)

## Context

Scaffolding `apps/lirih_app` requires an organization / Android application ID, and `deploy/.env.example` requires a domain placeholder. Hosted cloud provider and region selection (which affects UU PDP 27/2022 cross-border transfer consent) is only required when preparing the hosted beta in Phase 6.

## Decision (Amended 2026-12-18)

1. **Application ID / Bundle ID:** `tech.kousozo.lirih` (Android `applicationId` and macOS/iOS `bundleID`; updated from `id.biz.litexly.lirih` per Ghani's request on 2026-12-18. Internal Kotlin source packages remain `id.biz.litexly.lirih` to avoid noisy refactor churn).
2. **Hosted domain:** Undecided for now; keep placeholder (`notes.example.com`) in `deploy/.env.example`.
3. **Hosted provider & region:** Deferred until Phase 6.

## Consequences

- Android package name and desktop bundle identifiers are consistent from Day 1.
- No premature cloud vendor lock-in; `lirih-server` remains standard Postgres 16 + S3-compatible storage.
