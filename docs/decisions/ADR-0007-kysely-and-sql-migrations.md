# ADR-0007: Kysely + Plain Forward-Only SQL Migrations for Server DB

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-6, I-8, I-20

## Context

`lirih-server` stores ops, device logs, devices, vaults, and recovery blobs in Postgres 16. The schema is small (5 core tables) and requires explicit transaction control for `seq = last + 1` enforcement, binary `bytea` columns, and Postgres `LISTEN/NOTIFY` for realtime pings.

## Decision

Use **Kysely** (strictly typed SQL query builder over `pg`) paired with **plain, forward-only SQL migration files** committed in `server/migrations/`.

## Consequences

- Full compile-time type safety on queries without an ORM runtime layer hiding SQL or transaction boundaries.
- Migrations are auditable, reviewable raw Postgres SQL and never modified once applied (§12).
- Clean interop with `pg` for `LISTEN/NOTIFY` and explicit row locking.
