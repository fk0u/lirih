# Self-Hosting Lirih

Run your own Lirih sync stack (`lirih-server`, Postgres 16, MinIO, and Caddy with automatic TLS) on any Linux VM with a domain name.

## Quick Start

```bash
git clone https://github.com/fk0u/lirih.git
cd lirih/deploy
cp .env.example .env
# Edit .env: set LIRIH_DOMAIN, POSTGRES_PASSWORD, MINIO_ROOT_PASSWORD, and JWT_SECRET (32+ random chars)
docker compose up -d --build
```

Verify health:

```bash
curl -fsS https://<your-domain>/healthz
```

## Important: Data Controller Responsibility

Even though Lirih is end-to-end encrypted and your server only stores ciphertext, your server still processes personal metadata (IP addresses, access timestamps, random device IDs, and bucketed storage sizes).

**When you self-host Lirih for yourself or others, YOU are the data controller** for that metadata under applicable privacy laws (including Indonesia's UU PDP 27/2022 and GDPR). You are responsible for:

- Securing your host OS, firewall, and TLS configuration.
- Setting and honoring your own IP log retention policy (default: ~7 days).
- Maintaining encrypted backups and testing restores (see [`docs/runbooks/backup-and-restore.md`](../docs/runbooks/backup-and-restore.md)).
- Honoring user deletion requests and AGPL-3.0-only source disclosure if you modify the server and offer it over a network.
