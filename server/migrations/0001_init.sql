-- 0001_init.sql — Lirih Server initial Postgres 16 schema (forward-only, ADR-0007).
--
-- Additions beyond docs/Lirih-Plan.pdf §07 (noted per MASTER_PROMPT §6.8):
--   1. Foreign keys with ON DELETE CASCADE from child tables to vaults(vault_id).
--   2. Explicit NOT NULL constraints on every required column.
--   3. vaults.recovery_sign_pub (bytea) for Ed25519 full-loss recovery reset authorization (ADR-0005).
--   4. vaults.delete_requested_at (timestamptz) for the 7-day cancellable deletion flow (§6.10).
--   5. auth_challenges table for single-use Ed25519 challenge nonces (§6.4).
--   6. blobs table to track bucketed attachment sizes for quota enforcement (§6.9).
--   7. Secondary indexes on ops(vault_id, created_at) and devices(vault_id, status).

CREATE TABLE vaults (
  vault_id UUID PRIMARY KEY,
  plan TEXT NOT NULL DEFAULT 'free' CHECK (plan IN ('free', 'paid', 'selfhost')),
  quota_bytes BIGINT NOT NULL CHECK (quota_bytes >= 0),
  used_bytes BIGINT NOT NULL DEFAULT 0 CHECK (used_bytes >= 0),
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'pending_delete', 'deleted')),
  recovery_sign_pub BYTEA NOT NULL,
  delete_requested_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE devices (
  vault_id UUID NOT NULL REFERENCES vaults (vault_id) ON DELETE CASCADE,
  device_id UUID NOT NULL,
  sign_pub BYTEA NOT NULL,
  kex_pub BYTEA NOT NULL,
  status TEXT NOT NULL CHECK (status IN ('active', 'probation', 'stale', 'revoked')),
  max_v INT NOT NULL DEFAULT 1,
  max_suite INT NOT NULL DEFAULT 1,
  token_revoked_before TIMESTAMPTZ NOT NULL DEFAULT to_timestamp(0),
  last_seen TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (vault_id, device_id)
);

CREATE INDEX idx_devices_vault_status ON devices (vault_id, status);

CREATE TABLE device_log (
  vault_id UUID NOT NULL REFERENCES vaults (vault_id) ON DELETE CASCADE,
  idx BIGINT NOT NULL CHECK (idx >= 0),
  entry BYTEA NOT NULL,
  sig BYTEA NOT NULL,
  prev_hash BYTEA NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (vault_id, idx)
);

CREATE TABLE ops (
  vault_id UUID NOT NULL REFERENCES vaults (vault_id) ON DELETE CASCADE,
  device_id UUID NOT NULL,
  seq BIGINT NOT NULL CHECK (seq >= 1),
  v INT NOT NULL CHECK (v >= 1),
  suite INT NOT NULL CHECK (suite >= 1),
  epoch INT NOT NULL CHECK (epoch >= 1),
  header BYTEA NOT NULL,
  nonce BYTEA NOT NULL,
  body BYTEA NOT NULL,
  sig BYTEA NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (vault_id, device_id, seq),
  FOREIGN KEY (vault_id, device_id) REFERENCES devices (vault_id, device_id) ON DELETE CASCADE
);

CREATE INDEX idx_ops_vault_created ON ops (vault_id, created_at);

CREATE TABLE recovery_blob (
  vault_id UUID PRIMARY KEY REFERENCES vaults (vault_id) ON DELETE CASCADE,
  blob BYTEA NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE auth_challenges (
  challenge_id UUID PRIMARY KEY,
  vault_id UUID NOT NULL REFERENCES vaults (vault_id) ON DELETE CASCADE,
  device_id UUID NOT NULL,
  nonce BYTEA NOT NULL,
  issued_at_ms BIGINT NOT NULL,
  expires_at_ms BIGINT NOT NULL,
  consumed BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_auth_challenges_expires ON auth_challenges (expires_at_ms);

CREATE TABLE blobs (
  vault_id UUID NOT NULL REFERENCES vaults (vault_id) ON DELETE CASCADE,
  blob_id UUID NOT NULL,
  bucket_bytes BIGINT NOT NULL CHECK (bucket_bytes > 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (vault_id, blob_id)
);
