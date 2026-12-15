# lirih-server

Hono 4 on Node 26 LTS (ADR-0003), TypeScript strict, Kysely + forward-only SQL migrations (ADR-0007). Stores signed, encrypted ops and the device log in Postgres 16, attachments in S3-compatible storage, and runs the 90-second pairing relay. It never sees plaintext and never logs request bodies.
