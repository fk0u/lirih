# Runbook: Backup and Restore

All data stored by `lirih-server` in Postgres 16 and MinIO is **ciphertext** (encrypted client-side with each vault's random 256-bit Vault Key). Backups still contain routing metadata (`vault_id`, `device_id`, timestamps), so store backups encrypted at rest with restricted access and a fixed expiry window.

## 1. Backup Procedure

```bash
cd deploy
TIMESTAMP=$(date -u +%Y%m%dT%H%M%SZ)
mkdir -p ./backups/"$TIMESTAMP"

# 1. Postgres 16 logical dump (custom format)
docker compose exec -T postgres pg_dump -U lirih -Fc lirih \
  > "./backups/$TIMESTAMP/postgres.dump"

# 2. MinIO encrypted blobs mirror (using MinIO client `mc` or volume snapshot)
docker run --rm --network lirih_default \
  -v "$(pwd)/backups/$TIMESTAMP/blobs:/backup" \
  minio/mc:latest sh -c "
    mc alias set local http://minio:9000 \$MINIO_ROOT_USER \$MINIO_ROOT_PASSWORD &&
    mc mirror local/lirih-blobs /backup
  "
```

## 2. Restore Procedure (Fresh Host)

```bash
cd deploy
# 1. Boot Postgres and MinIO only
docker compose up -d postgres minio

# 2. Restore Postgres dump
docker compose exec -T postgres pg_restore -U lirih -d lirih --clean --if-exists \
  < "./backups/$TIMESTAMP/postgres.dump"

# 3. Restore MinIO ciphertext bucket
docker run --rm --network lirih_default \
  -v "$(pwd)/backups/$TIMESTAMP/blobs:/backup:ro" \
  minio/mc:latest sh -c "
    mc alias set local http://minio:9000 \$MINIO_ROOT_USER \$MINIO_ROOT_PASSWORD &&
    mc mb --ignore-existing local/lirih-blobs &&
    mc mirror /backup local/lirih-blobs
  "

# 4. Start lirih-server and Caddy
docker compose up -d server caddy
```

## 3. Restore Verification Checklist

- [ ] `GET /healthz` returns `200 OK` with expected `min_v`.
- [ ] An existing trusted device authenticates via `/v1/auth/challenge` + `/v1/auth/verify`.
- [ ] Client `syncAll()` verifies the restored device log head and op chain with zero `ChainBreakDetected` or `RollbackOrReplayDetected` warnings.
- [ ] At least one encrypted attachment downloads and decrypts cleanly.
- [ ] Old expired backups are deleted according to the retention policy stated in `docs/privacy.md`.
