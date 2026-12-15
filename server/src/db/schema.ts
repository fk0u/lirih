import type { Generated } from 'kysely';

export interface VaultsTable {
  vault_id: string;
  plan: string;
  quota_bytes: string;
  used_bytes: string;
  status: string;
  recovery_sign_pub: Buffer;
  delete_requested_at: Date | null;
  created_at: Generated<Date>;
}

export interface DevicesTable {
  vault_id: string;
  device_id: string;
  sign_pub: Buffer;
  kex_pub: Buffer;
  status: string;
  max_v: number;
  max_suite: number;
  token_revoked_before: Date;
  last_seen: Generated<Date>;
}

export interface DeviceLogTable {
  vault_id: string;
  idx: string;
  entry: Buffer;
  sig: Buffer;
  prev_hash: Buffer;
  created_at: Generated<Date>;
}

export interface OpsTable {
  vault_id: string;
  device_id: string;
  seq: string;
  v: number;
  suite: number;
  epoch: number;
  header: Buffer;
  nonce: Buffer;
  body: Buffer;
  sig: Buffer;
  created_at: Generated<Date>;
}

export interface RecoveryBlobTable {
  vault_id: string;
  blob: Buffer;
  updated_at: Date;
}

export interface AuthChallengesTable {
  challenge_id: string;
  vault_id: string;
  device_id: string;
  nonce: Buffer;
  issued_at_ms: string;
  expires_at_ms: string;
  consumed: boolean;
}

export interface BlobsTable {
  vault_id: string;
  blob_id: string;
  bucket_bytes: string;
  created_at: Generated<Date>;
}

export interface Database {
  vaults: VaultsTable;
  devices: DevicesTable;
  device_log: DeviceLogTable;
  ops: OpsTable;
  recovery_blob: RecoveryBlobTable;
  auth_challenges: AuthChallengesTable;
  blobs: BlobsTable;
}
