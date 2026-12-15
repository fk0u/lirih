import sodium from 'libsodium-wrappers-sumo';

export const OP_HEADER_WIRE_SIZE = 81;
export const ED25519_PUBLIC_KEY_BYTES = 32;
export const ED25519_SIGNATURE_BYTES = 64;

export interface ParsedOpHeader {
  readonly v: number;
  readonly suite: number;
  readonly vaultIdHex: string;
  readonly deviceIdHex: string;
  readonly seq: bigint;
  readonly prevHashHex: string;
  readonly epoch: number;
  readonly kind: number;
}

export type HeaderParseResult =
  | { readonly ok: true; readonly header: ParsedOpHeader }
  | {
      readonly ok: false;
      readonly code: 'INVALID_ENCODING' | 'UNSUPPORTED_VERSION';
      readonly detail: string;
    };

export function hexToBytes(hex: string): Uint8Array {
  if (hex.length % 2 !== 0) {
    throw new Error('Hex string must have even length');
  }
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) {
    out[i] = Number.parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  }
  return out;
}

export function bytesToHex(bytes: Uint8Array): string {
  let out = '';
  for (const b of bytes) {
    out += b.toString(16).padStart(2, '0');
  }
  return out;
}

/**
 * Parses the fixed-layout 81-byte Lirih v1 op header (`spec/protocol.md` §5.1, ADR-0006).
 *
 * Server uses this strictly for routing and `seq = last + 1` enforcement (I-6).
 */
export function parseOpHeader(bytes: Uint8Array): HeaderParseResult {
  if (bytes.byteLength !== OP_HEADER_WIRE_SIZE) {
    return {
      ok: false,
      code: 'INVALID_ENCODING',
      detail: `Op header must be ${String(OP_HEADER_WIRE_SIZE)} bytes`,
    };
  }
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const v = view.getUint16(0, false);
  const suite = view.getUint16(2, false);
  if (v === 0 || suite === 0) {
    return { ok: false, code: 'INVALID_ENCODING', detail: 'v and suite must be >= 1' };
  }
  if (v > 1 || suite > 1) {
    return {
      ok: false,
      code: 'UNSUPPORTED_VERSION',
      detail: `Unsupported v=${String(v)} suite=${String(suite)}`,
    };
  }
  const vaultIdHex = bytesToHex(bytes.subarray(4, 20));
  const deviceIdHex = bytesToHex(bytes.subarray(20, 36));
  const seq = view.getBigUint64(36, false);
  if (seq < 1n) {
    return { ok: false, code: 'INVALID_ENCODING', detail: 'seq must be >= 1' };
  }
  const prevHashHex = bytesToHex(bytes.subarray(44, 76));
  const epoch = view.getUint32(76, false);
  if (epoch < 1) {
    return { ok: false, code: 'INVALID_ENCODING', detail: 'epoch must be >= 1' };
  }
  const kind = view.getUint8(80);
  if (kind < 1 || kind > 4) {
    return { ok: false, code: 'INVALID_ENCODING', detail: `Unknown kind=${String(kind)}` };
  }
  return {
    ok: true,
    header: { v, suite, vaultIdHex, deviceIdHex, seq, prevHashHex, epoch, kind },
  };
}

/** Builds the canonical Ed25519 auth challenge transcript (`spec/protocol.md` §9). */
export function buildAuthChallengeTranscript(params: {
  vaultIdHex: string;
  deviceIdHex: string;
  challengeIdHex: string;
  nonceHex: string;
  issuedAtMs: bigint;
  expiresAtMs: bigint;
}): Uint8Array {
  const label = new TextEncoder().encode('lirih/v1/auth-challenge');
  const vaultId = hexToBytes(params.vaultIdHex);
  const deviceId = hexToBytes(params.deviceIdHex);
  const challengeId = hexToBytes(params.challengeIdHex);
  const nonce = hexToBytes(params.nonceHex);
  const out = new Uint8Array(label.byteLength + 1 + 16 + 16 + 16 + 32 + 8 + 8);
  let pos = 0;
  out.set(label, pos);
  pos += label.byteLength;
  out[pos++] = 0;
  out.set(vaultId, pos);
  pos += 16;
  out.set(deviceId, pos);
  pos += 16;
  out.set(challengeId, pos);
  pos += 16;
  out.set(nonce, pos);
  pos += 32;
  const view = new DataView(out.buffer, out.byteOffset, out.byteLength);
  view.setBigUint64(pos, params.issuedAtMs, false);
  pos += 8;
  view.setBigUint64(pos, params.expiresAtMs, false);
  return out;
}

/** Verifies a detached Ed25519 signature using libsodium (I-3, §6.4). */
export async function verifyEd25519Detached(
  publicKey32: Uint8Array,
  message: Uint8Array,
  signature64: Uint8Array,
): Promise<boolean> {
  await sodium.ready;
  if (
    publicKey32.byteLength !== ED25519_PUBLIC_KEY_BYTES ||
    signature64.byteLength !== ED25519_SIGNATURE_BYTES
  ) {
    return false;
  }
  return sodium.crypto_sign_verify_detached(signature64, message, publicKey32);
}
