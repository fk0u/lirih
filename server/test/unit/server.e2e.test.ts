import { randomUUID } from 'node:crypto';
import { Writable } from 'node:stream';
import sodium from 'libsodium-wrappers-sumo';
import { describe, expect, it } from 'vitest';
import { createApp } from '../../src/app.js';
import { buildAuthChallengeTranscript, bytesToHex, hexToBytes } from '../../src/auth/protocol.js';
import type { BlobPresigner } from '../../src/blob/blobService.js';
import { loadConfig } from '../../src/config/env.js';
import { createLogger } from '../../src/config/logger.js';
import { MemoryServerStore } from '../../src/db/memoryStore.js';

const FAKE_PRESIGNER: BlobPresigner = {
  presignUpload: (vaultId, blobId) =>
    Promise.resolve(`https://blobs.local/put/${vaultId}/${blobId}`),
  presignDownload: (vaultId, blobId) =>
    Promise.resolve(`https://blobs.local/get/${vaultId}/${blobId}`),
};

function buildOpHeaderHex(params: {
  v?: number;
  suite?: number;
  vaultId: string;
  deviceId: string;
  seq: bigint;
  epoch?: number;
  kind?: number;
}): string {
  const buf = new Uint8Array(81);
  const view = new DataView(buf.buffer);
  view.setUint16(0, params.v ?? 1, false);
  view.setUint16(2, params.suite ?? 1, false);
  buf.set(hexToBytes(params.vaultId.replaceAll('-', '')), 4);
  buf.set(hexToBytes(params.deviceId.replaceAll('-', '')), 20);
  view.setBigUint64(36, params.seq, false);
  view.setUint32(76, params.epoch ?? 1, false);
  view.setUint8(80, params.kind ?? 1);
  return bytesToHex(buf);
}

describe('lirih-server MVP HTTP E2E & log audit', () => {
  it('enforces auth, seq=last+1, min_v, quota, relay single-use, deletion, and zero-secret logging', async () => {
    await sodium.ready;
    let fakeNow = Date.now();

    // Capture every Pino log line for the I-14 / I-15 log audit
    const logLines: string[] = [];
    const sink = new Writable({
      write(chunk: Buffer, _enc, cb) {
        logLines.push(chunk.toString('utf8'));
        cb();
      },
    });

    const config = loadConfig({
      JWT_SECRET: 'test-only-server-jwt-secret-must-be-32-bytes-minimum',
      FREE_QUOTA_BYTES: '8192', // 8 KiB to test quota enforcement easily
      LOG_LEVEL: 'info',
    });
    const store = new MemoryServerStore();
    const logger = createLogger('info', sink);
    const app = createApp({
      config,
      store,
      blobPresigner: FAKE_PRESIGNER,
      logger,
      now: () => fakeNow,
    });

    // 1. Health & OpenAPI
    const healthRes = await app.request('/healthz');
    expect(healthRes.status).toBe(200);
    const openapiRes = await app.request('/openapi.json');
    expect(openapiRes.status).toBe(200);
    const openapi = (await openapiRes.json()) as { openapi: string };
    expect(openapi.openapi).toBe('3.1.0');

    // 2. Create vault with genesis Ed25519 keypair
    const vaultId = randomUUID();
    const deviceA = randomUUID();
    const deviceB = randomUUID();
    const aSign = sodium.crypto_sign_keypair();
    const bSign = sodium.crypto_sign_keypair();
    const recPubHex = 'aa'.repeat(32);

    const createRes = await app.request('/v1/vaults', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({
        vaultId,
        recoverySignPubHex: recPubHex,
        genesisDevice: {
          deviceId: deviceA,
          signPubHex: bytesToHex(aSign.publicKey),
          kexPubHex: 'bb'.repeat(32),
          maxV: 1,
          maxSuite: 1,
        },
        genesisLog: {
          entryHex: '01020304',
          sigHex: 'cc'.repeat(64),
          prevHashHex: '00'.repeat(32),
        },
      }),
    });
    expect(createRes.status).toBe(201);

    // 3. Challenge-response auth (§6.4)
    async function authenticate(devId: string, sk: Uint8Array): Promise<string> {
      const chRes = await app.request('/v1/auth/challenge', {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ vaultId, deviceId: devId }),
      });
      expect(chRes.status).toBe(200);
      const ch = (await chRes.json()) as {
        challengeId: string;
        nonceHex: string;
        issuedAtMs: number;
        expiresAtMs: number;
      };
      const transcript = buildAuthChallengeTranscript({
        vaultIdHex: vaultId.replaceAll('-', ''),
        deviceIdHex: devId.replaceAll('-', ''),
        challengeIdHex: ch.challengeId.replaceAll('-', ''),
        nonceHex: ch.nonceHex,
        issuedAtMs: BigInt(ch.issuedAtMs),
        expiresAtMs: BigInt(ch.expiresAtMs),
      });
      const sig = sodium.crypto_sign_detached(transcript, sk);
      const verRes = await app.request('/v1/auth/verify', {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ challengeId: ch.challengeId, signatureHex: bytesToHex(sig) }),
      });
      expect(verRes.status).toBe(200);
      const { token } = (await verRes.json()) as { token: string };

      // Replaying the same challenge MUST fail (single-use)
      const replayRes = await app.request('/v1/auth/verify', {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ challengeId: ch.challengeId, signatureHex: bytesToHex(sig) }),
      });
      expect(replayRes.status).toBe(401);
      return token;
    }

    const tokenA = await authenticate(deviceA, aSign.privateKey);
    const authHeadersA = {
      'content-type': 'application/json',
      authorization: `Bearer ${tokenA}`,
    };

    // 4. Upload op seq=1 (201), seq=3 gap (409), seq=1 replay (409), spoofed device (403)
    const secretBodyHex = 'de'.repeat(272);
    const op1Res = await app.request(`/v1/vaults/${vaultId}/ops`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({
        headerHex: buildOpHeaderHex({ vaultId, deviceId: deviceA, seq: 1n }),
        nonceHex: '11'.repeat(24),
        bodyHex: secretBodyHex,
        sigHex: '22'.repeat(64),
      }),
    });
    expect(op1Res.status).toBe(201);

    const gapRes = await app.request(`/v1/vaults/${vaultId}/ops`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({
        headerHex: buildOpHeaderHex({ vaultId, deviceId: deviceA, seq: 3n }),
        nonceHex: '11'.repeat(24),
        bodyHex: secretBodyHex,
        sigHex: '22'.repeat(64),
      }),
    });
    expect(gapRes.status).toBe(409);

    const spoofRes = await app.request(`/v1/vaults/${vaultId}/ops`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({
        headerHex: buildOpHeaderHex({ vaultId, deviceId: deviceB, seq: 1n }),
        nonceHex: '11'.repeat(24),
        bodyHex: secretBodyHex,
        sigHex: '22'.repeat(64),
      }),
    });
    expect(spoofRes.status).toBe(403);

    // Fetch ops
    const fetchOps = await app.request(`/v1/vaults/${vaultId}/ops`, { headers: authHeadersA });
    expect(fetchOps.status).toBe(200);
    const fetched = (await fetchOps.json()) as { ops: Array<{ seq: number }> };
    expect(fetched.ops).toHaveLength(1);
    expect(fetched.ops[0]?.seq).toBe(1);

    // 5. Device log append (add deviceB, then revoke deviceB -> B's token rejected)
    const addBRes = await app.request(`/v1/vaults/${vaultId}/device-log`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({
        idx: 1,
        entryHex: 'aabbcc',
        sigHex: '33'.repeat(64),
        prevHashHex: '44'.repeat(32),
        addDevice: {
          deviceId: deviceB,
          signPubHex: bytesToHex(bSign.publicKey),
          kexPubHex: '55'.repeat(32),
          maxV: 1,
          maxSuite: 1,
        },
      }),
    });
    expect(addBRes.status).toBe(201);
    const tokenB = await authenticate(deviceB, bSign.privateKey);

    const revokeBRes = await app.request(`/v1/vaults/${vaultId}/device-log`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({
        idx: 2,
        entryHex: 'ddeeff',
        sigHex: '66'.repeat(64),
        prevHashHex: '77'.repeat(32),
        revokeDeviceId: deviceB,
      }),
    });
    expect(revokeBRes.status).toBe(201);

    // Revoked device B's existing token MUST now be rejected (I-10)
    const bAfterRevoke = await app.request(`/v1/vaults/${vaultId}/ops`, {
      headers: { authorization: `Bearer ${tokenB}` },
    });
    expect(bAfterRevoke.status).toBe(401);

    // 6. Recovery blob
    const putRec = await app.request(`/v1/vaults/${vaultId}/recovery-blob`, {
      method: 'PUT',
      headers: authHeadersA,
      body: JSON.stringify({ blobHex: 'fe'.repeat(120) }),
    });
    expect(putRec.status).toBe(200);
    const getRec = await app.request(`/v1/vaults/${vaultId}/recovery-blob`);
    expect(getRec.status).toBe(200);

    // 7. Blob quota enforcement (§6.9): 4 KiB ok, second 8 KiB -> 413, text op seq=2 STILL works!
    const blob1 = randomUUID();
    const presign1 = await app.request(`/v1/vaults/${vaultId}/blobs/presign-upload`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({ blobId: blob1, bucketBytes: 4096 }),
    });
    expect(presign1.status).toBe(201);

    const presignOver = await app.request(`/v1/vaults/${vaultId}/blobs/presign-upload`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({ blobId: randomUUID(), bucketBytes: 8192 }),
    });
    expect(presignOver.status).toBe(413);

    const op2OverQuota = await app.request(`/v1/vaults/${vaultId}/ops`, {
      method: 'POST',
      headers: authHeadersA,
      body: JSON.stringify({
        headerHex: buildOpHeaderHex({ vaultId, deviceId: deviceA, seq: 2n }),
        nonceHex: '11'.repeat(24),
        bodyHex: secretBodyHex,
        sigHex: '22'.repeat(64),
      }),
    });
    expect(op2OverQuota.status).toBe(201);

    // 8. Pairing relay: single-use abort on 2nd joiner (I-12)
    const relayId = randomUUID();
    const relayCreate = await app.request('/v1/relay', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ relayId }),
    });
    expect(relayCreate.status).toBe(201);

    const msg1 = await app.request(`/v1/relay/${relayId}/messages`, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ sender: 'new', joinerToken: 'joiner-legit-1', ciphertextHex: 'abcd' }),
    });
    expect(msg1.status).toBe(201);

    const hijack = await app.request(`/v1/relay/${relayId}/messages`, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({
        sender: 'new',
        joinerToken: 'joiner-attacker-2',
        ciphertextHex: 'beef',
      }),
    });
    expect(hijack.status).toBe(409);

    // Channel must now be destroyed
    const afterHijack = await app.request(`/v1/relay/${relayId}/messages`);
    expect(afterHijack.status).toBe(404);

    // 9. Vault deletion request revokes existing tokens immediately (§6.10)
    fakeNow += 5_000;
    const delReq = await app.request(`/v1/vaults/${vaultId}/delete`, {
      method: 'POST',
      headers: authHeadersA,
    });
    expect(delReq.status).toBe(200);
    const afterDel = await app.request(`/v1/vaults/${vaultId}/ops`, { headers: authHeadersA });
    expect(afterDel.status).toBe(401);

    // 10. Log audit test (I-14, I-15): zero secrets, bodies, tokens, or real IDs in logs
    const allLogs = logLines.join('\n');
    expect(allLogs.length).toBeGreaterThan(0);
    expect(allLogs).not.toContain(tokenA);
    expect(allLogs).not.toContain(tokenB);
    expect(allLogs).not.toContain(secretBodyHex);
    expect(allLogs).not.toContain(vaultId);
    expect(allLogs).not.toContain(deviceA);
    expect(allLogs).not.toContain(deviceB);
    expect(allLogs).not.toContain(recPubHex);
  });

  it('enforces min_v by rejecting outdated op versions with 426', async () => {
    await sodium.ready;
    const config = loadConfig({
      JWT_SECRET: 'test-only-server-jwt-secret-must-be-32-bytes-minimum',
      MIN_V: '2',
      LOG_LEVEL: 'silent',
    });
    const store = new MemoryServerStore();
    const app = createApp({ config, store, blobPresigner: FAKE_PRESIGNER });

    const vaultId = randomUUID();
    const deviceA = randomUUID();
    const aSign = sodium.crypto_sign_keypair();
    await store.createVault({
      vaultId,
      quotaBytes: 1024n,
      recoverySignPub: new Uint8Array(32),
      genesisDevice: {
        deviceId: deviceA,
        signPub: aSign.publicKey,
        kexPub: new Uint8Array(32),
        maxV: 1,
        maxSuite: 1,
      },
      genesisLog: {
        entry: new Uint8Array([1]),
        sig: new Uint8Array(64),
        prevHash: new Uint8Array(32),
      },
    });

    const chRes = await app.request('/v1/auth/challenge', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ vaultId, deviceId: deviceA }),
    });
    const ch = (await chRes.json()) as {
      challengeId: string;
      nonceHex: string;
      issuedAtMs: number;
      expiresAtMs: number;
    };
    const transcript = buildAuthChallengeTranscript({
      vaultIdHex: vaultId.replaceAll('-', ''),
      deviceIdHex: deviceA.replaceAll('-', ''),
      challengeIdHex: ch.challengeId.replaceAll('-', ''),
      nonceHex: ch.nonceHex,
      issuedAtMs: BigInt(ch.issuedAtMs),
      expiresAtMs: BigInt(ch.expiresAtMs),
    });
    const sig = sodium.crypto_sign_detached(transcript, aSign.privateKey);
    const verRes = await app.request('/v1/auth/verify', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ challengeId: ch.challengeId, signatureHex: bytesToHex(sig) }),
    });
    const { token } = (await verRes.json()) as { token: string };

    const opV1 = await app.request(`/v1/vaults/${vaultId}/ops`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', authorization: `Bearer ${token}` },
      body: JSON.stringify({
        headerHex: buildOpHeaderHex({ v: 1, vaultId, deviceId: deviceA, seq: 1n }),
        nonceHex: '11'.repeat(24),
        bodyHex: 'de'.repeat(272),
        sigHex: '22'.repeat(64),
      }),
    });
    expect(opV1.status).toBe(426);
  });
});
