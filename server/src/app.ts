import { randomBytes, randomUUID } from 'node:crypto';
import { Hono } from 'hono';
import { streamSSE } from 'hono/streaming';
import type { Logger } from 'pino';
import { ZodError, z } from 'zod';
import { type DeviceJwtClaims, JwtService } from './auth/jwt.js';
import {
  buildAuthChallengeTranscript,
  bytesToHex,
  hexToBytes,
  parseOpHeader,
  verifyEd25519Detached,
} from './auth/protocol.js';
import type { BlobPresigner } from './blob/blobService.js';
import type { ServerConfig } from './config/env.js';
import { createLogger } from './config/logger.js';
import type { ServerStore } from './db/store.js';
import { HttpProblemError } from './errors/problem.js';
import { RateLimiter } from './limits/rateLimiter.js';
import { buildOpenApiSpec } from './openapi.js';
import { RealtimeNotifier } from './realtime/notifier.js';
import { PairingRelay } from './relay/pairingRelay.js';

const HexString = z.string().regex(/^[0-9a-f]+$/i, 'Must be valid hex');
const UuidString = z.uuid();

const CreateVaultSchema = z.object({
  vaultId: UuidString,
  recoverySignPubHex: HexString.length(64),
  genesisDevice: z.object({
    deviceId: UuidString,
    signPubHex: HexString.length(64),
    kexPubHex: HexString.length(64),
    maxV: z.number().int().min(1).default(1),
    maxSuite: z.number().int().min(1).default(1),
  }),
  genesisLog: z.object({
    entryHex: HexString.min(2),
    sigHex: HexString.length(128),
    prevHashHex: HexString.length(64),
  }),
});

const AuthChallengeRequestSchema = z.object({
  vaultId: UuidString,
  deviceId: UuidString,
});

const AuthVerifySchema = z.object({
  challengeId: UuidString,
  signatureHex: HexString.length(128),
});

const OpUploadSchema = z.object({
  headerHex: HexString.length(162),
  nonceHex: HexString.length(48),
  bodyHex: HexString.min(544),
  sigHex: HexString.length(128),
});

const OpBatchSchema = z.object({
  ops: z.array(OpUploadSchema).min(1).max(200),
});

const AppendDeviceLogSchema = z.object({
  idx: z.coerce.bigint().min(1n),
  entryHex: HexString.min(2),
  sigHex: HexString.length(128),
  prevHashHex: HexString.length(64),
  addDevice: z
    .object({
      deviceId: UuidString,
      signPubHex: HexString.length(64),
      kexPubHex: HexString.length(64),
      maxV: z.number().int().min(1).default(1),
      maxSuite: z.number().int().min(1).default(1),
    })
    .optional(),
  revokeDeviceId: UuidString.optional(),
});

const PutRecoveryBlobSchema = z.object({
  blobHex: HexString.min(2),
});

const PresignUploadSchema = z.object({
  blobId: UuidString,
  bucketBytes: z.number().int().positive().max(26_214_400),
});

const CreateRelaySchema = z.object({
  relayId: UuidString,
});

const PostRelayMessageSchema = z.object({
  sender: z.enum(['trusted', 'new']),
  joinerToken: z.string().min(8).max(128).optional(),
  ciphertextHex: HexString.min(2).max(65_536),
});

function stripUuidDashes(uuid: string): string {
  return uuid.replaceAll('-', '').toLowerCase();
}

export interface AppDependencies {
  readonly config: ServerConfig;
  readonly store: ServerStore;
  readonly blobPresigner: BlobPresigner;
  readonly logger?: Logger;
  readonly notifier?: RealtimeNotifier;
  readonly relay?: PairingRelay;
  readonly rateLimiter?: RateLimiter;
  readonly now?: () => number;
}

export function createApp(deps: AppDependencies): Hono {
  const logger = deps.logger ?? createLogger(deps.config.LOG_LEVEL);
  const jwt = new JwtService(deps.config.JWT_SECRET, deps.config.JWT_TTL_SECONDS);
  const notifier = deps.notifier ?? new RealtimeNotifier();
  const relay = deps.relay ?? new PairingRelay(deps.config.PAIRING_RELAY_TTL_SECONDS);
  const rateLimiter = deps.rateLimiter ?? new RateLimiter();
  const now = deps.now ?? (() => Date.now());

  const app = new Hono();

  // Structured privacy-safe request logger (I-14, I-15: never logs bodies, headers, or real IDs)
  app.use('*', async (c, next) => {
    const start = now();
    await next();
    const durationMs = Math.max(0, now() - start);
    logger.info({
      event: 'http_request',
      method: c.req.method,
      path: c.req.path.replace(
        /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/gi,
        ':id',
      ),
      status: c.res.status,
      durationMs,
    });
  });

  app.onError((err, c) => {
    if (err instanceof HttpProblemError) {
      return c.json(err.toProblemJson(), err.status, {
        'content-type': 'application/problem+json',
      });
    }
    if (err instanceof ZodError) {
      return c.json(
        {
          type: 'urn:lirih:problem:validation_error',
          title: 'Validation Error',
          status: 400,
          detail: 'Request failed schema validation',
        },
        400,
        { 'content-type': 'application/problem+json' },
      );
    }
    logger.error({ event: 'unhandled_error', name: err.name });
    return c.json(
      {
        type: 'urn:lirih:problem:internal_error',
        title: 'Internal Server Error',
        status: 500,
        detail: 'An unexpected error occurred',
      },
      500,
      { 'content-type': 'application/problem+json' },
    );
  });

  function clientIp(c: { req: { header: (name: string) => string | undefined } }): string {
    return c.req.header('x-forwarded-for')?.split(',')[0]?.trim() ?? 'local';
  }

  function enforceRateLimit(key: string, maxRequests: number, windowMs: number): void {
    const res = rateLimiter.checkAndRecord(key, maxRequests, windowMs, now());
    if (!res.allowed) {
      throw new HttpProblemError(
        429,
        'rate_limited',
        'Too Many Requests',
        `Rate limit exceeded; retry after ${String(res.retryAfterSeconds)}s`,
      );
    }
  }

  async function requireAuth(
    authHeader: string | undefined,
    expectedVaultId: string,
  ): Promise<DeviceJwtClaims> {
    if (!authHeader?.startsWith('Bearer ')) {
      throw new HttpProblemError(401, 'missing_token', 'Unauthorized', 'Missing bearer token');
    }
    const token = authHeader.slice('Bearer '.length).trim();
    const claims = await jwt.verify(token);
    if (claims.vaultId !== expectedVaultId) {
      throw new HttpProblemError(403, 'vault_forbidden', 'Forbidden', 'Token not valid for vault');
    }
    const device = await deps.store.getDevice(claims.vaultId, claims.deviceId);
    if (!device || (device.status !== 'active' && device.status !== 'probation')) {
      throw new HttpProblemError(401, 'device_revoked', 'Unauthorized', 'Device is not active');
    }
    if (claims.issuedAtMs <= device.tokenRevokedBeforeMs) {
      throw new HttpProblemError(401, 'token_revoked', 'Unauthorized', 'Token has been revoked');
    }
    return claims;
  }

  // Health & OpenAPI
  app.get('/healthz', (c) => c.json({ status: 'ok', min_v: deps.config.MIN_V }));
  app.get('/openapi.json', (c) => c.json(buildOpenApiSpec(deps.config.MIN_V)));

  // Create vault
  app.post('/v1/vaults', async (c) => {
    enforceRateLimit(`create_vault:${clientIp(c)}`, 10, 3_600_000);
    const body = CreateVaultSchema.parse(await c.req.json());
    await deps.store.createVault({
      vaultId: body.vaultId,
      quotaBytes: BigInt(deps.config.FREE_QUOTA_BYTES),
      recoverySignPub: hexToBytes(body.recoverySignPubHex),
      genesisDevice: {
        deviceId: body.genesisDevice.deviceId,
        signPub: hexToBytes(body.genesisDevice.signPubHex),
        kexPub: hexToBytes(body.genesisDevice.kexPubHex),
        maxV: body.genesisDevice.maxV,
        maxSuite: body.genesisDevice.maxSuite,
      },
      genesisLog: {
        entry: hexToBytes(body.genesisLog.entryHex),
        sig: hexToBytes(body.genesisLog.sigHex),
        prevHash: hexToBytes(body.genesisLog.prevHashHex),
      },
    });
    return c.json({ vaultId: body.vaultId, status: 'active' }, 201);
  });

  // Challenge auth (§6.4)
  app.post('/v1/auth/challenge', async (c) => {
    const body = AuthChallengeRequestSchema.parse(await c.req.json());
    enforceRateLimit(`auth_ip:${clientIp(c)}`, 30, 60_000);
    enforceRateLimit(`auth_dev:${body.deviceId}`, 30, 60_000);

    const device = await deps.store.getDevice(body.vaultId, body.deviceId);
    if (!device || (device.status !== 'active' && device.status !== 'probation')) {
      throw new HttpProblemError(
        401,
        'device_unauthorized',
        'Unauthorized',
        'Device not eligible for auth',
      );
    }

    const challengeId = randomUUID();
    const nonce = new Uint8Array(randomBytes(32));
    const issuedAtMs = BigInt(now());
    const expiresAtMs = issuedAtMs + 60_000n;
    await deps.store.createAuthChallenge({
      challengeId,
      vaultId: body.vaultId,
      deviceId: body.deviceId,
      nonce,
      issuedAtMs,
      expiresAtMs,
      consumed: false,
    });
    return c.json({
      challengeId,
      nonceHex: bytesToHex(nonce),
      issuedAtMs: Number(issuedAtMs),
      expiresAtMs: Number(expiresAtMs),
    });
  });

  app.post('/v1/auth/verify', async (c) => {
    enforceRateLimit(`auth_verify:${clientIp(c)}`, 30, 60_000);
    const body = AuthVerifySchema.parse(await c.req.json());
    const ch = await deps.store.consumeAuthChallenge(body.challengeId);
    if (!ch) {
      throw new HttpProblemError(
        401,
        'invalid_challenge',
        'Unauthorized',
        'Challenge unknown or already used',
      );
    }
    if (BigInt(now()) > ch.expiresAtMs) {
      throw new HttpProblemError(401, 'expired_challenge', 'Unauthorized', 'Challenge expired');
    }
    const device = await deps.store.getDevice(ch.vaultId, ch.deviceId);
    if (!device || (device.status !== 'active' && device.status !== 'probation')) {
      throw new HttpProblemError(401, 'device_revoked', 'Unauthorized', 'Device not active');
    }
    const transcript = buildAuthChallengeTranscript({
      vaultIdHex: stripUuidDashes(ch.vaultId),
      deviceIdHex: stripUuidDashes(ch.deviceId),
      challengeIdHex: stripUuidDashes(ch.challengeId),
      nonceHex: bytesToHex(ch.nonce),
      issuedAtMs: ch.issuedAtMs,
      expiresAtMs: ch.expiresAtMs,
    });
    const valid = await verifyEd25519Detached(
      device.signPub,
      transcript,
      hexToBytes(body.signatureHex),
    );
    if (!valid) {
      throw new HttpProblemError(
        401,
        'invalid_signature',
        'Unauthorized',
        'Challenge signature invalid',
      );
    }
    const token = await jwt.sign(ch.vaultId, ch.deviceId);
    return c.json({ token, expiresInSeconds: deps.config.JWT_TTL_SECONDS });
  });

  // Device log
  app.get('/v1/vaults/:vaultId/device-log', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const afterIdx = BigInt(c.req.query('afterIdx') ?? '-1');
    const rows = await deps.store.getDeviceLog(vaultId, afterIdx);
    return c.json({
      entries: rows.map((r) => ({
        idx: Number(r.idx),
        entryHex: bytesToHex(r.entry),
        sigHex: bytesToHex(r.sig),
        prevHashHex: bytesToHex(r.prevHash),
      })),
    });
  });

  app.post('/v1/vaults/:vaultId/device-log', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const body = AppendDeviceLogSchema.parse(await c.req.json());
    const result = await deps.store.appendDeviceLog({
      vaultId,
      idx: body.idx,
      entry: hexToBytes(body.entryHex),
      sig: hexToBytes(body.sigHex),
      prevHash: hexToBytes(body.prevHashHex),
    });
    if (result === 'conflict') {
      throw new HttpProblemError(
        409,
        'device_log_conflict',
        'Conflict',
        'Device log idx must equal last + 1',
      );
    }
    if (body.addDevice) {
      await deps.store.upsertDeviceFromLog({
        vaultId,
        deviceId: body.addDevice.deviceId,
        signPub: hexToBytes(body.addDevice.signPubHex),
        kexPub: hexToBytes(body.addDevice.kexPubHex),
        status: 'probation',
        maxV: body.addDevice.maxV,
        maxSuite: body.addDevice.maxSuite,
      });
    }
    if (body.revokeDeviceId) {
      await deps.store.revokeDevice(vaultId, body.revokeDeviceId, now());
    }
    notifier.notifyNewOp(vaultId);
    return c.json({ idx: Number(body.idx) }, 201);
  });

  async function processOpUpload(
    vaultId: string,
    claims: DeviceJwtClaims,
    rawOp: z.infer<typeof OpUploadSchema>,
  ): Promise<bigint> {
    const headerBytes = hexToBytes(rawOp.headerHex);
    const parsed = parseOpHeader(headerBytes);
    if (!parsed.ok) {
      throw new HttpProblemError(400, 'invalid_header', 'Bad Request', parsed.detail);
    }
    // I-19: enforce min_v
    if (parsed.header.v < deps.config.MIN_V) {
      throw new HttpProblemError(
        426,
        'client_upgrade_required',
        'Upgrade Required',
        `Minimum supported protocol version is ${String(deps.config.MIN_V)}`,
      );
    }
    // §6.8: token can only write for its own vault_id and device_id
    if (
      parsed.header.vaultIdHex !== stripUuidDashes(vaultId) ||
      parsed.header.deviceIdHex !== stripUuidDashes(claims.deviceId)
    ) {
      throw new HttpProblemError(
        403,
        'device_mismatch',
        'Forbidden',
        'Op header vault_id/device_id does not match authenticated token',
      );
    }
    const inserted = await deps.store.insertOpStrict({
      vaultId,
      deviceId: claims.deviceId,
      seq: parsed.header.seq,
      v: parsed.header.v,
      suite: parsed.header.suite,
      epoch: parsed.header.epoch,
      header: headerBytes,
      nonce: hexToBytes(rawOp.nonceHex),
      body: hexToBytes(rawOp.bodyHex),
      sig: hexToBytes(rawOp.sigHex),
    });
    if (inserted === 'seq_conflict') {
      throw new HttpProblemError(409, 'seq_conflict', 'Conflict', 'Op seq must equal last + 1');
    }
    return parsed.header.seq;
  }

  // Ops upload & fetch (§6.8, §6.9)
  app.post('/v1/vaults/:vaultId/ops', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    const claims = await requireAuth(c.req.header('authorization'), vaultId);
    enforceRateLimit(`ops:${claims.deviceId}`, 100, 60_000);
    const body = OpUploadSchema.parse(await c.req.json());
    const seq = await processOpUpload(vaultId, claims, body);
    notifier.notifyNewOp(vaultId);
    return c.json({ seq: Number(seq) }, 201);
  });

  app.post('/v1/vaults/:vaultId/ops/batch', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    const claims = await requireAuth(c.req.header('authorization'), vaultId);
    enforceRateLimit(`ops_batch:${claims.deviceId}`, 20, 60_000);
    const body = OpBatchSchema.parse(await c.req.json());
    const accepted: number[] = [];
    for (const op of body.ops) {
      const seq = await processOpUpload(vaultId, claims, op);
      accepted.push(Number(seq));
    }
    notifier.notifyNewOp(vaultId);
    return c.json({ accepted }, 201);
  });

  app.get('/v1/vaults/:vaultId/ops', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const afterParam = c.req.query('after');
    const afterMap: Record<string, bigint> = {};
    if (afterParam) {
      for (const pair of afterParam.split(',')) {
        const [dev, seqStr] = pair.split(':');
        if (dev && seqStr) {
          afterMap[UuidString.parse(dev)] = BigInt(seqStr);
        }
      }
    }
    const rows = await deps.store.getOps(vaultId, afterMap);
    return c.json({
      ops: rows.map((r) => ({
        deviceId: r.deviceId,
        seq: Number(r.seq),
        v: r.v,
        suite: r.suite,
        epoch: r.epoch,
        headerHex: bytesToHex(r.header),
        nonceHex: bytesToHex(r.nonce),
        bodyHex: bytesToHex(r.body),
        sigHex: bytesToHex(r.sig),
      })),
    });
  });

  // Recovery blob (§6.6)
  app.get('/v1/vaults/:vaultId/recovery-blob', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    const row = await deps.store.getRecoveryBlob(vaultId);
    if (!row) {
      throw new HttpProblemError(404, 'not_found', 'Not Found', 'Recovery blob not found');
    }
    return c.json({ blobHex: bytesToHex(row.blob), updatedAt: row.updatedAt.toISOString() });
  });

  app.put('/v1/vaults/:vaultId/recovery-blob', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const body = PutRecoveryBlobSchema.parse(await c.req.json());
    await deps.store.upsertRecoveryBlob(vaultId, hexToBytes(body.blobHex), new Date(now()));
    return c.json({ status: 'updated' });
  });

  // Vault 7-day cancellable deletion (§6.10)
  app.post('/v1/vaults/:vaultId/delete', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const requestedAt = new Date(now());
    await deps.store.requestVaultDelete(vaultId, requestedAt);
    const deleteAfter = new Date(requestedAt.getTime() + 7 * 86_400_000);
    return c.json({ status: 'pending_delete', deleteAfter: deleteAfter.toISOString() });
  });

  app.post('/v1/vaults/:vaultId/delete/cancel', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    await deps.store.cancelVaultDelete(vaultId);
    return c.json({ status: 'active' });
  });

  // Presigned S3 blobs with quota checks (§6.7, §6.9)
  app.post('/v1/vaults/:vaultId/blobs/presign-upload', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const body = PresignUploadSchema.parse(await c.req.json());
    const quota = await deps.store.reserveBlobQuota(vaultId, body.blobId, BigInt(body.bucketBytes));
    if (quota === 'not_found') {
      throw new HttpProblemError(404, 'vault_not_found', 'Not Found', 'Vault not found');
    }
    if (quota === 'over_quota') {
      // §6.9: refuse attachment upload over quota; reading and text ops continue working
      throw new HttpProblemError(
        413,
        'quota_exceeded',
        'Quota Exceeded',
        'Vault attachment storage quota exceeded',
      );
    }
    const uploadUrl = await deps.blobPresigner.presignUpload(
      vaultId,
      body.blobId,
      body.bucketBytes,
    );
    return c.json({ blobId: body.blobId, uploadUrl }, 201);
  });

  app.get('/v1/vaults/:vaultId/blobs/:blobId/presign-download', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    const blobId = UuidString.parse(c.req.param('blobId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    const exists = await deps.store.hasBlob(vaultId, blobId);
    if (!exists) {
      throw new HttpProblemError(404, 'blob_not_found', 'Not Found', 'Blob not found');
    }
    const downloadUrl = await deps.blobPresigner.presignDownload(vaultId, blobId);
    return c.json({ blobId, downloadUrl });
  });

  // Realtime content-free SSE pings (§6.3, I-15)
  app.get('/v1/vaults/:vaultId/events', async (c) => {
    const vaultId = UuidString.parse(c.req.param('vaultId'));
    await requireAuth(c.req.header('authorization'), vaultId);
    return streamSSE(c, async (stream) => {
      const unsub = notifier.subscribe(vaultId, () => {
        void stream.writeSSE({ event: 'new_op', data: '{}' });
      });
      await stream.writeSSE({ event: 'ready', data: '{}' });
      await new Promise<void>((resolve) => {
        stream.onAbort(() => {
          unsub();
          resolve();
        });
      });
    });
  });

  // 90-second single-use pairing relay (§6.5, §6.9, I-12)
  app.post('/v1/relay', async (c) => {
    enforceRateLimit(`relay_create:${clientIp(c)}`, 10, 3_600_000);
    const body = CreateRelaySchema.parse(await c.req.json());
    const channel = relay.createChannel(body.relayId, now());
    return c.json(channel, 201);
  });

  app.post('/v1/relay/:relayId/messages', async (c) => {
    const relayId = UuidString.parse(c.req.param('relayId'));
    const body = PostRelayMessageSchema.parse(await c.req.json());
    const msg = relay.postMessage({
      relayId,
      sender: body.sender,
      ...(body.joinerToken !== undefined ? { joinerToken: body.joinerToken } : {}),
      ciphertextHex: body.ciphertextHex,
      nowMs: now(),
    });
    return c.json(msg, 201);
  });

  app.get('/v1/relay/:relayId/messages', (c) => {
    const relayId = UuidString.parse(c.req.param('relayId'));
    const afterSeq = Number(c.req.query('afterSeq') ?? '0');
    const messages = relay.getMessages(relayId, afterSeq, now());
    return c.json({ messages });
  });

  app.delete('/v1/relay/:relayId', (c) => {
    const relayId = UuidString.parse(c.req.param('relayId'));
    relay.closeChannel(relayId);
    return c.body(null, 204);
  });

  return app;
}
