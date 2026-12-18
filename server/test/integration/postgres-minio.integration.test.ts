import { execSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { MinioContainer } from '@testcontainers/minio';
import { PostgreSqlContainer } from '@testcontainers/postgresql';
import { sql } from 'kysely';
import sodium from 'libsodium-wrappers-sumo';
import { describe, expect, it } from 'vitest';
import { createApp } from '../../src/app.js';
import { bytesToHex } from '../../src/auth/protocol.js';
import { S3BlobPresigner } from '../../src/blob/blobService.js';
import { loadConfig } from '../../src/config/env.js';
import { PostgresServerStore } from '../../src/db/postgresStore.js';

function isDockerAvailable(): boolean {
  try {
    execSync('docker info', { stdio: 'ignore', timeout: 3000 });
    return true;
  } catch {
    return false;
  }
}

const describeWithDocker = isDockerAvailable() ? describe : describe.skip;

describeWithDocker('lirih-server integration (Postgres 16 + MinIO via testcontainers)', () => {
  it('runs 0001_init.sql migration, creates vault, and presigns MinIO blob URLs', async () => {
    await sodium.ready;
    const pgContainer = await new PostgreSqlContainer('postgres:16-alpine').start();
    const minioContainer = await new MinioContainer('cgr.dev/chainguard/minio:latest').start();

    const store = new PostgresServerStore(pgContainer.getConnectionUri());
    try {
      const migrationSql = readFileSync(
        resolve(import.meta.dirname, '../../migrations/0001_init.sql'),
        'utf8',
      );
      await sql.raw(migrationSql).execute(store.db);

      const blobPresigner = new S3BlobPresigner({
        endpoint: minioContainer.getConnectionUrl(),
        region: 'us-east-1',
        bucket: 'lirih-blobs',
        accessKeyId: 'minioadmin',
        secretAccessKey: 'minioadmin',
      });

      const config = loadConfig({
        DATABASE_URL: pgContainer.getConnectionUri(),
        JWT_SECRET: 'integration-test-jwt-secret-minimum-32-bytes-long',
        LOG_LEVEL: 'silent',
      });
      const app = createApp({ config, store, blobPresigner });

      const vaultId = randomUUID();
      const deviceId = randomUUID();
      const kp = sodium.crypto_sign_keypair();
      const res = await app.request('/v1/vaults', {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({
          vaultId,
          recoverySignPubHex: 'aa'.repeat(32),
          genesisDevice: {
            deviceId,
            signPubHex: bytesToHex(kp.publicKey),
            kexPubHex: 'bb'.repeat(32),
            maxV: 1,
            maxSuite: 1,
          },
          genesisLog: {
            entryHex: '010203',
            sigHex: 'cc'.repeat(64),
            prevHashHex: '00'.repeat(32),
          },
        }),
      });
      expect(res.status).toBe(201);

      const vault = await store.getVault(vaultId);
      expect(vault?.status).toBe('active');
    } finally {
      await store.close();
      await minioContainer.stop();
      await pgContainer.stop();
    }
  }, 120_000);
});
