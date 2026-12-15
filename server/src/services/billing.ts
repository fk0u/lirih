export type PlanTier = 'free' | 'paid' | 'selfhost';

export interface PlanEntitlements {
  readonly plan: PlanTier;
  readonly quotaBytes: bigint;
  readonly maxDevices: number;
  readonly maxAttachmentBytes: number;
}

/**
 * Quota and billing abstraction (§10 Phase 6).
 *
 * No external payment provider is integrated without Ghani's approval (§12).
 */
export interface BillingProvider {
  getEntitlements(plan: PlanTier): PlanEntitlements;
}

export class DefaultBillingProvider implements BillingProvider {
  private readonly freeQuotaBytes: bigint;
  private readonly freeMaxDevices: number;

  public constructor(freeQuotaBytes: bigint = 1_073_741_824n, freeMaxDevices: number = 3) {
    this.freeQuotaBytes = freeQuotaBytes;
    this.freeMaxDevices = freeMaxDevices;
  }

  public getEntitlements(plan: PlanTier): PlanEntitlements {
    switch (plan) {
      case 'selfhost':
        return {
          plan: 'selfhost',
          quotaBytes: BigInt(Number.MAX_SAFE_INTEGER),
          maxDevices: 1000,
          maxAttachmentBytes: 524_288_000,
        };
      case 'paid':
        return {
          plan: 'paid',
          quotaBytes: 53_687_091_200n, // 50 GiB
          maxDevices: 15,
          maxAttachmentBytes: 524_288_000, // 500 MiB
        };
      case 'free':
        return {
          plan: 'free',
          quotaBytes: this.freeQuotaBytes, // ~1 GiB
          maxDevices: this.freeMaxDevices, // 3 devices
          maxAttachmentBytes: 26_214_400, // 25 MiB MVP limit
        };
    }
  }
}
