import { Kysely, PostgresDialect, sql } from 'kysely';
import { Pool } from 'pg';
import { HttpProblemError } from '../errors/problem.js';
import type { Database } from './schema.js';
import type {
  AuthChallengeRow,
  DeviceLogRow,
  DeviceRecord,
  DeviceStatus,
  OpRow,
  RecoveryBlobRow,
  ServerStore,
  VaultRecord,
  VaultStatus,
} from './store.js';

/**
 * Production Postgres 16 [ServerStore] powered by Kysely (ADR-0007).
 *
 * Enforces `seq = last + 1` and `idx = last + 1` inside explicit serializable
 * / locked transactions (§6.8).
 */
export class PostgresServerStore implements ServerStore {
  public readonly db: Kysely<Database>;
  private readonly pool: Pool;

  public constructor(connectionString: string) {
    this.pool = new Pool({ connectionString });
    this.db = new Kysely<Database>({
      dialect: new PostgresDialect({ pool: this.pool }),
    });
  }

  public async close(): Promise<void> {
    await this.db.destroy();
  }

  public async createVault(params: {
    vaultId: string;
    quotaBytes: bigint;
    recoverySignPub: Uint8Array;
    genesisDevice: {
      deviceId: string;
      signPub: Uint8Array;
      kexPub: Uint8Array;
      maxV: number;
      maxSuite: number;
    };
    genesisLog: {
      entry: Uint8Array;
      sig: Uint8Array;
      prevHash: Uint8Array;
    };
  }): Promise<void> {
    try {
      await this.db.transaction().execute(async (trx) => {
        await trx
          .insertInto('vaults')
          .values({
            vault_id: params.vaultId,
            plan: 'free',
            quota_bytes: params.quotaBytes.toString(),
            used_bytes: '0',
            status: 'active',
            recovery_sign_pub: Buffer.from(params.recoverySignPub),
            delete_requested_at: null,
          })
          .execute();
        await trx
          .insertInto('devices')
          .values({
            vault_id: params.vaultId,
            device_id: params.genesisDevice.deviceId,
            sign_pub: Buffer.from(params.genesisDevice.signPub),
            kex_pub: Buffer.from(params.genesisDevice.kexPub),
            status: 'active',
            max_v: params.genesisDevice.maxV,
            max_suite: params.genesisDevice.maxSuite,
            token_revoked_before: new Date(0),
          })
          .execute();
        await trx
          .insertInto('device_log')
          .values({
            vault_id: params.vaultId,
            idx: '0',
            entry: Buffer.from(params.genesisLog.entry),
            sig: Buffer.from(params.genesisLog.sig),
            prev_hash: Buffer.from(params.genesisLog.prevHash),
          })
          .execute();
      });
    } catch (err: unknown) {
      if (typeof err === 'object' && err !== null && 'code' in err && err.code === '23505') {
        throw new HttpProblemError(
          409,
          'vault_exists',
          'Vault already exists',
          'Vault already exists',
        );
      }
      throw err;
    }
  }

  public async getVault(vaultId: string): Promise<VaultRecord | null> {
    const row = await this.db
      .selectFrom('vaults')
      .selectAll()
      .where('vault_id', '=', vaultId)
      .executeTakeFirst();
    if (!row) return null;
    return {
      vaultId: row.vault_id,
      plan: row.plan as 'free' | 'paid' | 'selfhost',
      quotaBytes: BigInt(row.quota_bytes),
      usedBytes: BigInt(row.used_bytes),
      status: row.status as VaultStatus,
      recoverySignPub: new Uint8Array(row.recovery_sign_pub),
      deleteRequestedAt: row.delete_requested_at,
    };
  }

  public async requestVaultDelete(vaultId: string, now: Date): Promise<void> {
    await this.db.transaction().execute(async (trx) => {
      await trx
        .updateTable('vaults')
        .set({ status: 'pending_delete', delete_requested_at: now })
        .where('vault_id', '=', vaultId)
        .execute();
      await trx
        .updateTable('devices')
        .set({ token_revoked_before: now })
        .where('vault_id', '=', vaultId)
        .execute();
    });
  }

  public async cancelVaultDelete(vaultId: string): Promise<void> {
    await this.db
      .updateTable('vaults')
      .set({ status: 'active', delete_requested_at: null })
      .where('vault_id', '=', vaultId)
      .where('status', '=', 'pending_delete')
      .execute();
  }

  public async getDevice(vaultId: string, deviceId: string): Promise<DeviceRecord | null> {
    const row = await this.db
      .selectFrom('devices')
      .selectAll()
      .where('vault_id', '=', vaultId)
      .where('device_id', '=', deviceId)
      .executeTakeFirst();
    if (!row) return null;
    return {
      vaultId: row.vault_id,
      deviceId: row.device_id,
      signPub: new Uint8Array(row.sign_pub),
      kexPub: new Uint8Array(row.kex_pub),
      status: row.status as DeviceStatus,
      maxV: row.max_v,
      maxSuite: row.max_suite,
      tokenRevokedBeforeMs: row.token_revoked_before.getTime(),
    };
  }

  public async upsertDeviceFromLog(params: {
    vaultId: string;
    deviceId: string;
    signPub: Uint8Array;
    kexPub: Uint8Array;
    status: DeviceStatus;
    maxV: number;
    maxSuite: number;
  }): Promise<void> {
    await this.db
      .insertInto('devices')
      .values({
        vault_id: params.vaultId,
        device_id: params.deviceId,
        sign_pub: Buffer.from(params.signPub),
        kex_pub: Buffer.from(params.kexPub),
        status: params.status,
        max_v: params.maxV,
        max_suite: params.maxSuite,
        token_revoked_before: new Date(0),
      })
      .onConflict((oc) =>
        oc.columns(['vault_id', 'device_id']).doUpdateSet({
          status: params.status,
          max_v: params.maxV,
          max_suite: params.maxSuite,
        }),
      )
      .execute();
  }

  public async revokeDevice(vaultId: string, deviceId: string, nowMs: number): Promise<void> {
    await this.db
      .updateTable('devices')
      .set({ status: 'revoked', token_revoked_before: new Date(nowMs) })
      .where('vault_id', '=', vaultId)
      .where('device_id', '=', deviceId)
      .execute();
  }

  public async getDeviceLog(vaultId: string, afterIdx: bigint): Promise<DeviceLogRow[]> {
    const rows = await this.db
      .selectFrom('device_log')
      .selectAll()
      .where('vault_id', '=', vaultId)
      .where('idx', '>', afterIdx.toString())
      .orderBy('idx', 'asc')
      .execute();
    return rows.map((r) => ({
      vaultId: r.vault_id,
      idx: BigInt(r.idx),
      entry: new Uint8Array(r.entry),
      sig: new Uint8Array(r.sig),
      prevHash: new Uint8Array(r.prev_hash),
    }));
  }

  public async appendDeviceLog(row: DeviceLogRow): Promise<'ok' | 'conflict'> {
    return this.db.transaction().execute(async (trx) => {
      // Lock vault row to serialize device_log appends
      await trx
        .selectFrom('vaults')
        .select('vault_id')
        .where('vault_id', '=', row.vaultId)
        .forUpdate()
        .executeTakeFirst();
      const last = await trx
        .selectFrom('device_log')
        .select('idx')
        .where('vault_id', '=', row.vaultId)
        .orderBy('idx', 'desc')
        .limit(1)
        .executeTakeFirst();
      const lastIdx = last ? BigInt(last.idx) : -1n;
      if (row.idx !== lastIdx + 1n) {
        return 'conflict';
      }
      await trx
        .insertInto('device_log')
        .values({
          vault_id: row.vaultId,
          idx: row.idx.toString(),
          entry: Buffer.from(row.entry),
          sig: Buffer.from(row.sig),
          prev_hash: Buffer.from(row.prevHash),
        })
        .execute();
      return 'ok';
    });
  }

  public async insertOpStrict(row: OpRow): Promise<'ok' | 'seq_conflict'> {
    return this.db.transaction().execute(async (trx) => {
      // Lock device row to enforce strictly sequential seq = last + 1 (§6.8, I-8)
      await trx
        .selectFrom('devices')
        .select('device_id')
        .where('vault_id', '=', row.vaultId)
        .where('device_id', '=', row.deviceId)
        .forUpdate()
        .executeTakeFirst();
      const last = await trx
        .selectFrom('ops')
        .select('seq')
        .where('vault_id', '=', row.vaultId)
        .where('device_id', '=', row.deviceId)
        .orderBy('seq', 'desc')
        .limit(1)
        .executeTakeFirst();
      const lastSeq = last ? BigInt(last.seq) : 0n;
      if (row.seq !== lastSeq + 1n) {
        return 'seq_conflict';
      }
      await trx
        .insertInto('ops')
        .values({
          vault_id: row.vaultId,
          device_id: row.deviceId,
          seq: row.seq.toString(),
          v: row.v,
          suite: row.suite,
          epoch: row.epoch,
          header: Buffer.from(row.header),
          nonce: Buffer.from(row.nonce),
          body: Buffer.from(row.body),
          sig: Buffer.from(row.sig),
        })
        .execute();
      await sql`SELECT pg_notify('lirih_new_op', ${row.vaultId})`.execute(trx);
      return 'ok';
    });
  }

  public async getOps(vaultId: string, afterSeqByDevice: Record<string, bigint>): Promise<OpRow[]> {
    const rows = await this.db
      .selectFrom('ops')
      .selectAll()
      .where('vault_id', '=', vaultId)
      .orderBy('created_at', 'asc')
      .orderBy('seq', 'asc')
      .execute();
    return rows
      .map((r) => ({
        vaultId: r.vault_id,
        deviceId: r.device_id,
        seq: BigInt(r.seq),
        v: r.v,
        suite: r.suite,
        epoch: r.epoch,
        header: new Uint8Array(r.header),
        nonce: new Uint8Array(r.nonce),
        body: new Uint8Array(r.body),
        sig: new Uint8Array(r.sig),
      }))
      .filter((op) => op.seq > (afterSeqByDevice[op.deviceId] ?? 0n));
  }

  public async createAuthChallenge(row: AuthChallengeRow): Promise<void> {
    await this.db
      .insertInto('auth_challenges')
      .values({
        challenge_id: row.challengeId,
        vault_id: row.vaultId,
        device_id: row.deviceId,
        nonce: Buffer.from(row.nonce),
        issued_at_ms: row.issuedAtMs.toString(),
        expires_at_ms: row.expiresAtMs.toString(),
        consumed: false,
      })
      .execute();
  }

  public async consumeAuthChallenge(challengeId: string): Promise<AuthChallengeRow | null> {
    const row = await this.db
      .updateTable('auth_challenges')
      .set({ consumed: true })
      .where('challenge_id', '=', challengeId)
      .where('consumed', '=', false)
      .returningAll()
      .executeTakeFirst();
    if (!row) return null;
    return {
      challengeId: row.challenge_id,
      vaultId: row.vault_id,
      deviceId: row.device_id,
      nonce: new Uint8Array(row.nonce),
      issuedAtMs: BigInt(row.issued_at_ms),
      expiresAtMs: BigInt(row.expires_at_ms),
      consumed: true,
    };
  }

  public async getRecoveryBlob(vaultId: string): Promise<RecoveryBlobRow | null> {
    const row = await this.db
      .selectFrom('recovery_blob')
      .selectAll()
      .where('vault_id', '=', vaultId)
      .executeTakeFirst();
    if (!row) return null;
    return {
      vaultId: row.vault_id,
      blob: new Uint8Array(row.blob),
      updatedAt: row.updated_at,
    };
  }

  public async upsertRecoveryBlob(vaultId: string, blob: Uint8Array, now: Date): Promise<void> {
    await this.db
      .insertInto('recovery_blob')
      .values({ vault_id: vaultId, blob: Buffer.from(blob), updated_at: now })
      .onConflict((oc) =>
        oc.column('vault_id').doUpdateSet({ blob: Buffer.from(blob), updated_at: now }),
      )
      .execute();
  }

  public async reserveBlobQuota(
    vaultId: string,
    blobId: string,
    bucketBytes: bigint,
  ): Promise<'ok' | 'over_quota' | 'not_found'> {
    return this.db.transaction().execute(async (trx) => {
      const v = await trx
        .selectFrom('vaults')
        .select(['quota_bytes', 'used_bytes'])
        .where('vault_id', '=', vaultId)
        .forUpdate()
        .executeTakeFirst();
      if (!v) return 'not_found';
      const used = BigInt(v.used_bytes);
      const quota = BigInt(v.quota_bytes);
      if (used + bucketBytes > quota) return 'over_quota';
      await trx
        .updateTable('vaults')
        .set({ used_bytes: (used + bucketBytes).toString() })
        .where('vault_id', '=', vaultId)
        .execute();
      await trx
        .insertInto('blobs')
        .values({ vault_id: vaultId, blob_id: blobId, bucket_bytes: bucketBytes.toString() })
        .execute();
      return 'ok';
    });
  }

  public async hasBlob(vaultId: string, blobId: string): Promise<boolean> {
    const row = await this.db
      .selectFrom('blobs')
      .select('blob_id')
      .where('vault_id', '=', vaultId)
      .where('blob_id', '=', blobId)
      .executeTakeFirst();
    return row !== undefined;
  }
}
