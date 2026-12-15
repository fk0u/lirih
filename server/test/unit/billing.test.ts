import { describe, expect, it } from 'vitest';
import { DefaultBillingProvider } from '../../src/services/billing.js';

describe('DefaultBillingProvider quota & entitlement tiers', () => {
  it('returns distinct entitlements for free, paid, and unlimited self-host tiers', () => {
    const billing = new DefaultBillingProvider();

    const free = billing.getEntitlements('free');
    expect(free.quotaBytes).toBe(1_073_741_824n);
    expect(free.maxDevices).toBe(3);

    const paid = billing.getEntitlements('paid');
    expect(paid.quotaBytes).toBe(53_687_091_200n);
    expect(paid.maxDevices).toBeGreaterThan(free.maxDevices);

    const selfhost = billing.getEntitlements('selfhost');
    expect(selfhost.quotaBytes).toBeGreaterThan(paid.quotaBytes);
  });
});
