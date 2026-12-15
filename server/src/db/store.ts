export type DeviceStatus = 'active' | 'probation' | 'stale' | 'revoked';
export type VaultStatus = 'active' | 'pending_delete' | 'deleted';

export interface VaultRecord {
  readonly vaultId: string;
  readonly plan: 'free' | 'paid' | 'selfhost';
  readonly quotaBytes: bigint;
  readonly usedBytes: bigint;
  readonly status: VaultStatus;
  readonly recoverySignPub: Uint8Array;
  readonly deleteRequestedAt: Date | null;
}

export interface DeviceRecord {
  readonly vaultId: string;
  readonly deviceId: string;
  readonly signPub: Uint8Array;
  readonly kexPub: Uint8Array;
  readonly status: DeviceStatus;
  readonly maxV: number;
  readonly maxSuite: number;
  readonly tokenRevokedBeforeMs: number;
}

export interface DeviceLogRow {
  readonly vaultId: string;
  readonly idx: bigint;
  readonly entry: Uint8Array;
  readonly sig: Uint8Array;
  readonly prevHash: Uint8Array;
}

export interface OpRow {
  readonly vaultId: string;
  readonly deviceId: string;
  readonly seq: bigint;
  readonly v: number;
  readonly suite: number;
  readonly epoch: number;
  readonly header: Uint8Array;
  readonly nonce: Uint8Array;
  readonly body: Uint8Array;
  readonly sig: Uint8Array;
}

export interface AuthChallengeRow {
  readonly challengeId: string;
  readonly vaultId: string;
  readonly deviceId: string;
  readonly nonce: Uint8Array;
  readonly issuedAtMs: bigint;
  readonly expiresAtMs: bigint;
  readonly consumed: boolean;
}

export interface RecoveryBlobRow {
  readonly vaultId: string;
  readonly blob: Uint8Array;
  readonly updatedAt: Date;
}

export interface ServerStore {
  createVault(params: {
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
  }): Promise<void>;

  getVault(vaultId: string): Promise<VaultRecord | null>;
  requestVaultDelete(vaultId: string, now: Date): Promise<void>;
  cancelVaultDelete(vaultId: string): Promise<void>;

  getDevice(vaultId: string, deviceId: string): Promise<DeviceRecord | null>;
  upsertDeviceFromLog(params: {
    vaultId: string;
    deviceId: string;
    signPub: Uint8Array;
    kexPub: Uint8Array;
    status: DeviceStatus;
    maxV: number;
    maxSuite: number;
  }): Promise<void>;
  revokeDevice(vaultId: string, deviceId: string, nowMs: number): Promise<void>;

  getDeviceLog(vaultId: string, afterIdx: bigint): Promise<DeviceLogRow[]>;
  appendDeviceLog(row: DeviceLogRow): Promise<'ok' | 'conflict'>;

  insertOpStrict(row: OpRow): Promise<'ok' | 'seq_conflict'>;
  getOps(vaultId: string, afterSeqByDevice: Record<string, bigint>): Promise<OpRow[]>;

  createAuthChallenge(row: AuthChallengeRow): Promise<void>;
  consumeAuthChallenge(challengeId: string): Promise<AuthChallengeRow | null>;

  getRecoveryBlob(vaultId: string): Promise<RecoveryBlobRow | null>;
  upsertRecoveryBlob(vaultId: string, blob: Uint8Array, now: Date): Promise<void>;

  reserveBlobQuota(
    vaultId: string,
    blobId: string,
    bucketBytes: bigint,
  ): Promise<'ok' | 'over_quota' | 'not_found'>;
  hasBlob(vaultId: string, blobId: string): Promise<boolean>;
}
