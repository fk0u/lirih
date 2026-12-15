import { SignJWT, jwtVerify } from 'jose';
import { HttpProblemError } from '../errors/problem.js';

export interface DeviceJwtClaims {
  readonly vaultId: string;
  readonly deviceId: string;
  readonly issuedAtMs: number;
}

/**
 * Issues and verifies short-lived device-scoped JWTs using HS256 only (§6.4, §12).
 * Rejects `alg: none` and any algorithm other than HS256.
 */
export class JwtService {
  private readonly secretKey: Uint8Array;
  private readonly ttlSeconds: number;

  public constructor(secret: string, ttlSeconds: number) {
    this.secretKey = new TextEncoder().encode(secret);
    this.ttlSeconds = ttlSeconds;
  }

  public async sign(
    vaultId: string,
    deviceId: string,
    nowMs: number = Date.now(),
  ): Promise<string> {
    const iatSec = Math.floor(nowMs / 1000);
    return new SignJWT({ vid: vaultId })
      .setProtectedHeader({ alg: 'HS256', typ: 'JWT' })
      .setSubject(deviceId)
      .setIssuer('lirih-server')
      .setAudience('lirih-client')
      .setIssuedAt(iatSec)
      .setExpirationTime(iatSec + this.ttlSeconds)
      .sign(this.secretKey);
  }

  public async verify(token: string): Promise<DeviceJwtClaims> {
    try {
      const { payload } = await jwtVerify(token, this.secretKey, {
        algorithms: ['HS256'],
        issuer: 'lirih-server',
        audience: 'lirih-client',
      });
      const deviceId = payload.sub;
      const vaultId = payload['vid'];
      const iat = payload.iat;
      if (typeof deviceId !== 'string' || typeof vaultId !== 'string' || typeof iat !== 'number') {
        throw new HttpProblemError(401, 'invalid_token', 'Unauthorized', 'Invalid token claims');
      }
      return { vaultId, deviceId, issuedAtMs: iat * 1000 };
    } catch (err: unknown) {
      if (err instanceof HttpProblemError) throw err;
      throw new HttpProblemError(401, 'invalid_token', 'Unauthorized', 'Invalid or expired token');
    }
  }
}
