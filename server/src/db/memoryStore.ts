import { HttpProblemError } from '../errors/problem.js';
import type {
  AuthChallengeRow,
  DeviceLogRow,
  DeviceRecord,
  DeviceStatus,
  OpRow,
  RecoveryBlobRow,
  ServerStore,
  VaultRecord,
} from './store.js';

/**
 * In-memory [ServerStore] enforcing the exact same transactional invariants
 * (`seq = last + 1`, `idx = last + 1`, single-use challenges, quota limits)
 * for fast unit and HTTP E2E tests.
 */
export class MemoryServerStore implements ServerStore {
  private readonly vaults = new Map<string, VaultRecord>();
  private readonly devices = new Map<string, DeviceRecord>();
  private readonly deviceLogs = new Map<string, DeviceLogRow[]>();
  private readonly ops = new Map<string, OpRow[]>();
  private readonly challenges = new Map<string, AuthChallengeRow>();
  private readonly recoveryBlobs = new Map<string, RecoveryBlobRow>();
  private readonly blobs = new Map<string, bigint>();

  private deviceKey(vaultId: string, deviceId: string): string {
    return `${vaultId}:${deviceId}`;
  }

  private blobKey(vaultId: string, blobId: string): string {
    return `${vaultId}:${blobId}`;
  }

  public createVault(params: {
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
    if (this.vaults.has(params.vaultId)) {
      return Promise.reject(
        new HttpProblemError(409, 'vault_exists', 'Vault already exists', 'Vault already exists'),
      );
    }
    this.vaults.set(params.vaultId, {
      vaultId: params.vaultId,
      plan: 'free',
      quotaBytes: params.quotaBytes,
      usedBytes: 0n,
      status: 'active',
      recoverySignPub: params.recoverySignPub.slice(),
      deleteRequestedAt: null,
    });
    this.devices.set(this.deviceKey(params.vaultId, params.genesisDevice.deviceId), {
      vaultId: params.vaultId,
      deviceId: params.genesisDevice.deviceId,
      signPub: params.genesisDevice.signPub.slice(),
      kexPub: params.genesisDevice.kexPub.slice(),
      status: 'active',
      maxV: params.genesisDevice.maxV,
      maxSuite: params.genesisDevice.maxSuite,
      tokenRevokedBeforeMs: 0,
    });
    this.deviceLogs.set(params.vaultId, [
      {
        vaultId: params.vaultId,
        idx: 0n,
        entry: params.genesisLog.entry.slice(),
        sig: params.genesisLog.sig.slice(),
        prevHash: params.genesisLog.prevHash.slice(),
      },
    ]);
    this.ops.set(params.vaultId, []);
    return Promise.resolve();
  }

  public getVault(vaultId: string): Promise<VaultRecord | null> {
    return Promise.resolve(this.vaults.get(vaultId) ?? null);
  }

  public requestVaultDelete(vaultId: string, now: Date): Promise<void> {
    const v = this.vaults.get(vaultId);
    if (!v) return Promise.resolve();
    this.vaults.set(vaultId, { ...v, status: 'pending_delete', deleteRequestedAt: now });
    // §6.10: revoke all tokens immediately when deletion is requested
    const nowMs = now.getTime();
    for (const [k, dev] of this.devices.entries()) {
      if (dev.vaultId === vaultId) {
        this.devices.set(k, { ...dev, tokenRevokedBeforeMs: nowMs });
      }
    }
    return Promise.resolve();
  }

  public cancelVaultDelete(vaultId: string): Promise<void> {
    const v = this.vaults.get(vaultId);
    if (!v || v.status !== 'pending_delete') return Promise.resolve();
    this.vaults.set(vaultId, { ...v, status: 'active', deleteRequestedAt: null });
    return Promise.resolve();
  }

  public getDevice(vaultId: string, deviceId: string): Promise<DeviceRecord | null> {
    return Promise.resolve(this.devices.get(this.deviceKey(vaultId, deviceId)) ?? null);
  }

  public upsertDeviceFromLog(params: {
    vaultId: string;
    deviceId: string;
    signPub: Uint8Array;
    kexPub: Uint8Array;
    status: DeviceStatus;
    maxV: number;
    maxSuite: number;
  }): Promise<void> {
    const existing = this.devices.get(this.deviceKey(params.vaultId, params.deviceId));
    this.devices.set(this.deviceKey(params.vaultId, params.deviceId), {
      vaultId: params.vaultId,
      deviceId: params.deviceId,
      signPub: params.signPub.slice(),
      kexPub: params.kexPub.slice(),
      status: params.status,
      maxV: params.maxV,
      maxSuite: params.maxSuite,
      tokenRevokedBeforeMs: existing?.tokenRevokedBeforeMs ?? 0,
    });
    return Promise.resolve();
  }

  public revokeDevice(vaultId: string, deviceId: string, nowMs: number): Promise<void> {
    const k = this.deviceKey(vaultId, deviceId);
    const existing = this.devices.get(k);
    if (!existing) return Promise.resolve();
    this.devices.set(k, { ...existing, status: 'revoked', tokenRevokedBeforeMs: nowMs });
    return Promise.resolve();
  }

  public getDeviceLog(vaultId: string, afterIdx: bigint): Promise<DeviceLogRow[]> {
    const log = this.deviceLogs.get(vaultId) ?? [];
    return Promise.resolve(log.filter((r) => r.idx > afterIdx));
  }

  public appendDeviceLog(row: DeviceLogRow): Promise<'ok' | 'conflict'> {
    const log = this.deviceLogs.get(row.vaultId) ?? [];
    const lastIdx = log.length === 0 ? -1n : (log[log.length - 1]?.idx ?? -1n);
    if (row.idx !== lastIdx + 1n) {
      return Promise.resolve('conflict');
    }
    log.push({
      ...row,
      entry: row.entry.slice(),
      sig: row.sig.slice(),
      prevHash: row.prevHash.slice(),
    });
    this.deviceLogs.set(row.vaultId, log);
    return Promise.resolve('ok');
  }

  public insertOpStrict(row: OpRow): Promise<'ok' | 'seq_conflict'> {
    const list = this.ops.get(row.vaultId) ?? [];
    let lastSeq = 0n;
    for (const existing of list) {
      if (existing.deviceId === row.deviceId && existing.seq > lastSeq) {
        lastSeq = existing.seq;
      }
    }
    // §6.8 / I-8: enforce seq == last + 1 strictly
    if (row.seq !== lastSeq + 1n) {
      return Promise.resolve('seq_conflict');
    }
    list.push({
      ...row,
      header: row.header.slice(),
      nonce: row.nonce.slice(),
      body: row.body.slice(),
      sig: row.sig.slice(),
    });
    this.ops.set(row.vaultId, list);
    return Promise.resolve('ok');
  }

  public getOps(vaultId: string, afterSeqByDevice: Record<string, bigint>): Promise<OpRow[]> {
    const list = this.ops.get(vaultId) ?? [];
    return Promise.resolve(
      list.filter((op) => {
        const after = afterSeqByDevice[op.deviceId] ?? 0n;
        return op.seq > after;
      }),
    );
  }

  public createAuthChallenge(row: AuthChallengeRow): Promise<void> {
    this.challenges.set(row.challengeId, { ...row, nonce: row.nonce.slice() });
    return Promise.resolve();
  }

  public consumeAuthChallenge(challengeId: string): Promise<AuthChallengeRow | null> {
    const existing = this.challenges.get(challengeId);
    if (!existing || existing.consumed) {
      return Promise.resolve(null);
    }
    this.challenges.set(challengeId, { ...existing, consumed: true });
    return Promise.resolve(existing);
  }

  public getRecoveryBlob(vaultId: string): Promise<RecoveryBlobRow | null> {
    return Promise.resolve(this.recoveryBlobs.get(vaultId) ?? null);
  }

  public upsertRecoveryBlob(vaultId: string, blob: Uint8Array, now: Date): Promise<void> {
    this.recoveryBlobs.set(vaultId, { vaultId, blob: blob.slice(), updatedAt: now });
    return Promise.resolve();
  }

  public reserveBlobQuota(
    vaultId: string,
    blobId: string,
    bucketBytes: bigint,
  ): Promise<'ok' | 'over_quota' | 'not_found'> {
    const v = this.vaults.get(vaultId);
    if (!v) return Promise.resolve('not_found');
    if (v.usedBytes + bucketBytes > v.quotaBytes) {
      return Promise.resolve('over_quota');
    }
    this.vaults.set(vaultId, { ...v, usedBytes: v.usedBytes + bucketBytes });
    this.blobs.set(this.blobKey(vaultId, blobId), bucketBytes);
    return Promise.resolve('ok');
  }

  public hasBlob(vaultId: string, blobId: string): Promise<boolean> {
    return Promise.resolve(this.blobs.has(this.blobKey(vaultId, blobId)));
  }
}
