# ADR-0008: App Identifier, Domain Placeholder, and Deferred Hosted Region

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** None (product / deployment configuration)

## Context

Scaffolding `apps/lirih_app` requires an organization / Android application ID, and `deploy/.env.example` requires a domain placeholder. Hosted cloud provider and region selection (which affects UU PDP 27/2022 cross-border transfer consent) is only required when preparing the hosted beta in Phase 6.

## Decision

1. **Application ID / Organization:** `id.biz.litexly.lirih` (Android `applicationId` and Kotlin base package `id.biz.litexly.lirih`).
2. **Hosted domain:** Undecided for now; keep placeholder (`notes.example.com`) in `deploy/.env.example`.
3. **Hosted provider & region:** Deferred until Phase 6.

## Consequences

- Android package name and desktop bundle identifiers are consistent from Day 1.
- No premature cloud vendor lock-in; `lirih-server` remains standard Postgres 16 + S3-compatible storage.
