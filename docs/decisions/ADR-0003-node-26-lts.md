# ADR-0003: Server Runtime on Node 26 LTS

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Ghani (`fk0u`)
- **Invariants touched:** I-20

## Context

`docs/Lirih-Plan.pdf` §07 specifies Node 22 for `lirih-server`. Node 22 reaches end-of-life around April 2027, which is too close to the expected hosted beta window. The local development machine runs Node `v26.13.0` (Active LTS).

## Decision

Target **Node 26 LTS** (`>=26.0.0 <27.0.0`) for `server/` across `package.json` (`engines`), CI workflows, and the production `Dockerfile`.

## Consequences

- Long-term security patch coverage well beyond beta and v1 launch.
- Matches the local development environment (`v26.13.0`).
- **Deviation from `Lirih-Plan.pdf` §07:** Node 26 LTS replaces Node 22.
