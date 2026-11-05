import { test } from 'node:test';
import assert from 'node:assert/strict';

import { createOwnerSubscriptionDemoData } from '../demo/ownerSubscriptionDemoData.js';
import { createOwnerApiClient, ownerDemoContext as context } from './ownerPortalClient.js';
import { mapOwnerSubscription, getOwnerSubscriptions } from './ownerSubscriptionService.js';
import {
  visitUsage,
  expiryInfo,
  filterSubscriptions,
  subscriptionMetrics,
} from '../utils/subscriptionUtils.js';

const now = Date.parse('2026-10-31T00:00:00Z');
test('subscription KPIs distinguish active, pending activation, pending setup and expired', () => {
  const records = createOwnerSubscriptionDemoData(context.organizationId, now);
  const metrics = subscriptionMetrics(records, now, 30);
  assert.deepEqual(metrics, {
    total: 6,
    active: 2,
    pendingActivation: 2,
    pendingSetup: 1,
    expiringSoon: 1,
  });
  assert.equal(
    records.filter((r) => !r.startsAt).every((r) => r.expiresAt === null),
    true
  );
});
test('finite visit usage, overage, zero, missing and unlimited limits are safe', () => {
  assert.equal(visitUsage({ visitsUsed: 25, visitLimit: 100 }).percentage, 25);
  assert.equal(visitUsage({ visitsUsed: 125, visitLimit: 100 }).progress, 100);
  assert.equal(visitUsage({ visitsUsed: 125, visitLimit: 100 }).percentage, 125);
  assert.equal(visitUsage({ visitsUsed: 125, visitLimit: 100 }).remaining, 0);
  assert.equal(visitUsage({ visitsUsed: 0, visitLimit: 0 }).label, 'No visits included');
  assert.equal(visitUsage({ visitsUsed: 10, visitLimit: null }).percentage, null);
  assert.equal(visitUsage({ visitsUsed: 100, unlimited: true }).label, 'Unlimited');
  assert.equal(visitUsage({ visitsUsed: NaN, visitLimit: 100 }).used, null);
});
test('expiry severity uses real dates, threshold and actual start', () => {
  const records = createOwnerSubscriptionDemoData(context.organizationId, now);
  assert.equal(expiryInfo(records[0], now, 30).severity, 'Expiring Soon');
  assert.equal(expiryInfo(records[0], now, 5).severity, 'Normal');
  assert.equal(expiryInfo(records[2], now, 30).severity, 'Not Started');
  assert.equal(expiryInfo(records[4], now, 30).severity, 'Expired');
  assert.equal(expiryInfo({ ...records[0], expiresAt: 'invalid' }, now, 30).alert, false);
});
test('branch search and status filters combine', () => {
  const records = createOwnerSubscriptionDemoData(context.organizationId, now);
  assert.equal(filterSubscriptions(records, ' west ', 'PENDING_ACTIVATION').length, 1);
  assert.equal(filterSubscriptions(records, 'west', 'ACTIVE').length, 0);
  assert.equal(filterSubscriptions(records, '', 'ALL').length, records.length);
});
test('demo service requires owner identity and scopes records', async () => {
  const data = await getOwnerSubscriptions(context);
  assert.ok(data.records.every((r) => r.organizationId === context.organizationId));
  await assert.rejects(getOwnerSubscriptions({ ...context, role: 'HOSPITAL_ADMIN' }));
  assert.throws(() => createOwnerApiClient({ baseURL: '/' }));
});
test('real adapter calls only existing GET route and preserves ambiguous backend lifecycle', async () => {
  let called;
  const api = {
    get: async (url) => {
      called = url;
      return {
        data: {
          success: true,
          data: [
            {
              subscriptionId: 'sub-1',
              branchId: 'branch-1',
              branchName: 'Main',
              planName: 'Standard',
              status: 'PENDING',
              visitsAllowance: 100,
              visitsConsumed: 3,
              currentPeriodStart: null,
              currentPeriodEnd: null,
            },
          ],
        },
      };
    },
  };
  const response = await getOwnerSubscriptions(context, {
    mode: 'api',
    api,
    expiryWarningDays: 30,
  });
  assert.equal(called, '/api/v1/owner/subscriptions');
  assert.equal(response.records[0].status, 'PENDING');
  assert.equal(response.records[0].adminFirstLoginAt, undefined);
  assert.throws(() => mapOwnerSubscription({}, context.organizationId));
  await assert.rejects(
    getOwnerSubscriptions(context, {
      mode: 'api',
      api: { get: async () => ({ data: { success: false, message: 'Forbidden' } }) },
      expiryWarningDays: 30,
    }),
    /Forbidden/
  );
});
