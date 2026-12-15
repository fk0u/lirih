/**
 * In-memory sliding-window rate limiter (§6.9).
 * Keys are opaque buckets (e.g. `auth:${ip}`, `ops:${deviceId}`).
 */
export class RateLimiter {
  private readonly buckets = new Map<string, number[]>();

  public checkAndRecord(
    key: string,
    maxRequests: number,
    windowMs: number,
    nowMs: number = Date.now(),
  ): { allowed: boolean; retryAfterSeconds: number } {
    const cutoff = nowMs - windowMs;
    const prev = this.buckets.get(key) ?? [];
    const active = prev.filter((ts) => ts > cutoff);
    if (active.length >= maxRequests) {
      const oldest = active[0] ?? nowMs;
      const retryAfterSeconds = Math.max(1, Math.ceil((oldest + windowMs - nowMs) / 1000));
      this.buckets.set(key, active);
      return { allowed: false, retryAfterSeconds };
    }
    active.push(nowMs);
    this.buckets.set(key, active);
    return { allowed: true, retryAfterSeconds: 0 };
  }
}
