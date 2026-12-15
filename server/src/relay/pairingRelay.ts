import { HttpProblemError } from '../errors/problem.js';

export interface RelayMessage {
  readonly seq: number;
  readonly sender: 'trusted' | 'new';
  readonly ciphertextHex: string;
}

interface RelayChannel {
  readonly relayId: string;
  readonly expiresAtMs: number;
  joinerId: string | null;
  aborted: boolean;
  readonly messages: RelayMessage[];
}

/**
 * Ephemeral 90-second pairing relay (§6.5, §6.9, I-12).
 *
 * - Stores only ciphertext messages (server never sees plaintext).
 * - Maximum 5 messages per channel.
 * - Single-use: a second new device attempting to join the same `relay_id`
 *   immediately aborts and deletes the channel (I-12).
 */
export class PairingRelay {
  public static readonly MAX_MESSAGES = 5;
  private readonly channels = new Map<string, RelayChannel>();
  private readonly ttlMs: number;

  public constructor(ttlSeconds: number = 90) {
    this.ttlMs = ttlSeconds * 1000;
  }

  public createChannel(
    relayId: string,
    nowMs: number = Date.now(),
  ): { relayId: string; expiresAtMs: number } {
    this.pruneExpired(nowMs);
    if (this.channels.has(relayId)) {
      throw new HttpProblemError(
        409,
        'relay_exists',
        'Relay conflict',
        'Relay channel already exists',
      );
    }
    const expiresAtMs = nowMs + this.ttlMs;
    this.channels.set(relayId, {
      relayId,
      expiresAtMs,
      joinerId: null,
      aborted: false,
      messages: [],
    });
    return { relayId, expiresAtMs };
  }

  public postMessage(params: {
    relayId: string;
    sender: 'trusted' | 'new';
    joinerToken?: string;
    ciphertextHex: string;
    nowMs?: number;
  }): RelayMessage {
    const nowMs = params.nowMs ?? Date.now();
    this.pruneExpired(nowMs);
    const ch = this.channels.get(params.relayId);
    if (!ch || ch.aborted) {
      throw new HttpProblemError(
        404,
        'relay_not_found',
        'Relay unavailable',
        'Relay channel not found or expired',
      );
    }
    if (params.sender === 'new') {
      const token = params.joinerToken ?? '';
      if (token.length === 0) {
        throw new HttpProblemError(
          400,
          'missing_joiner',
          'Bad Request',
          'New device joiner token required',
        );
      }
      if (ch.joinerId === null) {
        ch.joinerId = token;
      } else if (ch.joinerId !== token) {
        // I-12: second device using the same QR immediately aborts and destroys the channel
        ch.aborted = true;
        this.channels.delete(params.relayId);
        throw new HttpProblemError(
          409,
          'relay_reuse_aborted',
          'Pairing aborted',
          'Duplicate device attempted to use single-use pairing channel',
        );
      }
    }
    if (ch.messages.length >= PairingRelay.MAX_MESSAGES) {
      throw new HttpProblemError(
        429,
        'relay_message_limit',
        'Too Many Requests',
        'Pairing relay message limit exceeded',
      );
    }
    const msg: RelayMessage = {
      seq: ch.messages.length + 1,
      sender: params.sender,
      ciphertextHex: params.ciphertextHex,
    };
    ch.messages.push(msg);
    return msg;
  }

  public getMessages(
    relayId: string,
    afterSeq: number = 0,
    nowMs: number = Date.now(),
  ): RelayMessage[] {
    this.pruneExpired(nowMs);
    const ch = this.channels.get(relayId);
    if (!ch || ch.aborted) {
      throw new HttpProblemError(
        404,
        'relay_not_found',
        'Relay unavailable',
        'Relay channel not found or expired',
      );
    }
    return ch.messages.filter((m) => m.seq > afterSeq);
  }

  public closeChannel(relayId: string): void {
    this.channels.delete(relayId);
  }

  private pruneExpired(nowMs: number): void {
    for (const [id, ch] of this.channels.entries()) {
      if (nowMs > ch.expiresAtMs) {
        this.channels.delete(id);
      }
    }
  }
}
