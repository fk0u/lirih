import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  buildAuthChallengeTranscript,
  bytesToHex,
  hexToBytes,
  parseOpHeader,
  verifyEd25519Detached,
} from '../../src/auth/protocol.js';

const VECTORS_DIR = resolve(import.meta.dirname, '../../../spec/test-vectors/v1');

interface OpVectorFile {
  vaultIdHex: string;
  deviceIdHex: string;
  deviceSignPubHex: string;
  ops: Array<{
    name: string;
    seq: number;
    epoch: number;
    kind: number;
    prevHashHex: string;
    headerHex: string;
    nonceHex: string;
    bodyHex: string;
    sigHex: string;
  }>;
}

interface AuthChallengeVectorFile {
  vaultIdHex: string;
  deviceIdHex: string;
  challengeIdHex: string;
  nonceHex: string;
  issuedAtMs: number;
  expiresAtMs: number;
  deviceSignPubHex: string;
  canonicalTranscriptHex: string;
  signatureHex: string;
}

describe('v1 golden vectors — TypeScript byte parity', () => {
  it('parses every v1 op header and verifies Ed25519 signatures', async () => {
    const raw = readFileSync(resolve(VECTORS_DIR, 'op_header_and_crypto.json'), 'utf8');
    const doc = JSON.parse(raw) as OpVectorFile;
    const pubKey = hexToBytes(doc.deviceSignPubHex);

    for (const op of doc.ops) {
      const headerBytes = hexToBytes(op.headerHex);
      const parsed = parseOpHeader(headerBytes);
      expect(parsed.ok).toBe(true);
      if (!parsed.ok) continue;

      expect(parsed.header.v).toBe(1);
      expect(parsed.header.suite).toBe(1);
      expect(parsed.header.vaultIdHex).toBe(doc.vaultIdHex);
      expect(parsed.header.deviceIdHex).toBe(doc.deviceIdHex);
      expect(parsed.header.seq).toBe(BigInt(op.seq));
      expect(parsed.header.prevHashHex).toBe(op.prevHashHex);
      expect(parsed.header.epoch).toBe(op.epoch);
      expect(parsed.header.kind).toBe(op.kind);

      // Verify Ed25519 over header || nonce || body (I-7)
      const nonce = hexToBytes(op.nonceHex);
      const body = hexToBytes(op.bodyHex);
      const sig = hexToBytes(op.sigHex);
      const signed = new Uint8Array(headerBytes.byteLength + nonce.byteLength + body.byteLength);
      signed.set(headerBytes, 0);
      signed.set(nonce, headerBytes.byteLength);
      signed.set(body, headerBytes.byteLength + nonce.byteLength);

      expect(await verifyEd25519Detached(pubKey, signed, sig)).toBe(true);

      // Tampered byte must fail
      const tampered = signed.slice();
      const firstByte = tampered[0];
      if (firstByte !== undefined) {
        tampered[0] = firstByte ^ 0x01;
      }
      expect(await verifyEd25519Detached(pubKey, tampered, sig)).toBe(false);
    }
  });

  it('matches auth challenge canonical transcript and verifies Ed25519 signature', async () => {
    const raw = readFileSync(resolve(VECTORS_DIR, 'auth_challenge.json'), 'utf8');
    const doc = JSON.parse(raw) as AuthChallengeVectorFile;

    const transcript = buildAuthChallengeTranscript({
      vaultIdHex: doc.vaultIdHex,
      deviceIdHex: doc.deviceIdHex,
      challengeIdHex: doc.challengeIdHex,
      nonceHex: doc.nonceHex,
      issuedAtMs: BigInt(doc.issuedAtMs),
      expiresAtMs: BigInt(doc.expiresAtMs),
    });
    expect(bytesToHex(transcript)).toBe(doc.canonicalTranscriptHex);

    const valid = await verifyEd25519Detached(
      hexToBytes(doc.deviceSignPubHex),
      transcript,
      hexToBytes(doc.signatureHex),
    );
    expect(valid).toBe(true);
  });
});
