import { requireOwner, requireOwned, unwrapOwnerResponse } from './ownerPortalClient.js';
import {
  subscriptionDemoConfig,
  createOwnerSubscriptionDemoData,
} from '../demo/ownerSubscriptionDemoData.js';

export function mapOwnerSubscription(dto, organizationId) {
  if (
    !dto ||
    !dto.subscriptionId ||
    typeof dto.branchName !== 'string' ||
    typeof dto.status !== 'string'
  )
    throw new Error('Unexpected subscription response.');
  return {
    id: dto.subscriptionId,
    organizationId,
    branchId: dto.branchId,
    branchName: dto.branchName,
    planId: dto.planId,
    planName: dto.planName || 'Not available',
    status: dto.status,
    visitsUsed: dto.visitsConsumed,
    visitLimit: dto.visitsAllowance,
    unlimited: false,
    startsAt: dto.currentPeriodStart,
    expiresAt: dto.currentPeriodEnd,
    adminFirstLoginAt: undefined,
    adminAccessStatus: 'Not supplied by subscription API',
  };
}
export async function getOwnerSubscriptions(
  context,
  { signal, mode = 'demo', api, expiryWarningDays } = {}
) {
  requireOwner(context);
  if (signal?.aborted) throw new Error('Request cancelled.');
  if (mode === 'demo')
    return {
      records: requireOwned(createOwnerSubscriptionDemoData(context.organizationId), context),
      mode,
      expiryWarningDays: subscriptionDemoConfig.expiryWarningDays,
      asOf: Date.now(),
    };
  if (mode !== 'api' || !api || !Number.isFinite(expiryWarningDays) || expiryWarningDays < 0)
    throw new Error('Authenticated API client and expiry configuration are required.');
  const response = unwrapOwnerResponse(await api.get('/api/v1/owner/subscriptions', { signal }));
  if (!Array.isArray(response)) throw new Error('Unexpected subscription list response.');
  // Preserve backend statuses: PENDING does not itself prove entitlement readiness or first login status.
  return {
    records: response.map((dto) => mapOwnerSubscription(dto, context.organizationId)),
    mode,
    expiryWarningDays,
    asOf: Date.now(),
  };
}
