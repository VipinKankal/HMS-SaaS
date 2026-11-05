import { test } from 'node:test';
import assert from 'node:assert/strict';

import { ownerBackendApi } from './ownerBackendApi.js';
import { ownerDemoContext as owner } from './ownerPortalClient.js';
import { today, toCents, pricingSchema, pricingModules } from '../schemas/ownerPricingSchema.js';
import {
  workspaceKey,
  readWorkspace,
  versionStatus,
  currentVersion,
  pricingDefaults,
  previewDemoPrice,
  publishDemoPrice,
  cancelDemoVersion,
  updateDemoNotifications,
} from './ownerWorkspaceService.js';

const memory = () => {
  const map = new Map();
  return { getItem: (key) => map.get(key) ?? null, setItem: (key, value) => map.set(key, value) };
};
const setup = (module = 'doctor') => {
  const storage = memory();
  const data = readWorkspace(owner, storage);
  const item = data.items.find((row) => row.module === module);
  const values = {
    ...pricingDefaults(item, currentVersion(data, item.id)),
    newPrice: '700.25',
    reason: 'Owner reviewed rate',
  };
  return { storage, data, item, values };
};
const tomorrow = () => {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  return date.toLocaleDateString('en-CA');
};
test('approved pricing forms contain 9+8+8+10+9 fields and 44 total', () => {
  assert.deepEqual(
    Object.values(pricingModules).map((module) => module.fields.length),
    [9, 8, 8, 10, 9]
  );
  assert.equal(Object.values(pricingModules).flatMap((module) => module.fields).length, 44);
});
test('currency uses exact integer cents and rejects invalid prices', () => {
  assert.equal(toCents('700.25'), 70025);
  assert.equal(toCents('0.10'), 10);
  for (const value of ['-1', '1.234', '1e4', 'NaN', '']) assert.throws(() => toCents(value));
});
test('field validation rejects invalid dates, past dates, missing reasons and negative charges', () => {
  const { values } = setup();
  for (const patch of [
    { effectiveFrom: '2000-01-01' },
    { effectiveFrom: '2027-02-30' },
    { reason: '  ' },
    { newPrice: '-10' },
    { followUpFee: 'bad' },
  ])
    assert.equal(pricingSchema('doctor').safeParse({ ...values, ...patch }).success, false);
  assert.equal(pricingSchema('doctor').safeParse(values).success, true);
});
test('publishing appends a version, preserves baseline and is retry-idempotent', () => {
  const { storage, data, item, values } = setup();
  const original = JSON.stringify(data.versions);
  const preview = previewDemoPrice(owner, 'doctor', item.id, values, storage);
  const saved = publishDemoPrice(owner, preview, 'op-one', storage);
  assert.equal(saved.versions.length, data.versions.length + 1);
  assert.equal(JSON.stringify(saved.versions.slice(0, -1)), original);
  assert.equal(currentVersion(saved, item.id).cents, 70025);
  assert.equal(
    publishDemoPrice(owner, preview, 'op-one', storage).versions.length,
    saved.versions.length
  );
  assert.equal(saved.history.length, 1);
  assert.equal(saved.notifications.length, 1);
});
test('future scheduling and cancellation preserve the active version and history', () => {
  const { storage, data, item, values } = setup();
  const preview = previewDemoPrice(
    owner,
    'doctor',
    item.id,
    { ...values, effectiveFrom: tomorrow() },
    storage
  );
  const saved = publishDemoPrice(owner, preview, 'op-future', storage);
  assert.equal(currentVersion(saved, item.id).id, currentVersion(data, item.id).id);
  assert.equal(versionStatus(saved, saved.versions.at(-1)), 'Scheduled');
  const cancelled = cancelDemoVersion(owner, 'op-future', storage);
  assert.equal(cancelled.versions.length, saved.versions.length);
  assert.equal(versionStatus(cancelled, cancelled.versions.at(-1)), 'Cancelled');
  assert.equal(cancelled.history.length, 2);
  assert.throws(() => cancelDemoVersion(owner, data.versions[0].id, storage));
});
test('bed rates, nursing, service charges and deposit are independent cents', () => {
  const { storage, item, values } = setup('bed');
  const preview = previewDemoPrice(
    owner,
    'bed',
    item.id,
    {
      ...values,
      newPrice: '1500',
      nursingCharge: '200',
      serviceCharge: '100',
      admissionDeposit: '5000',
    },
    storage
  );
  const saved = publishDemoPrice(owner, preview, 'op-bed', storage);
  const version = currentVersion(saved, item.id);
  assert.equal(version.cents, 150000);
  assert.deepEqual(version.components, {
    nursingCharge: 20000,
    serviceCharge: 10000,
    admissionDeposit: 500000,
  });
});
test('package price publication never activates a package or edits its coverage', () => {
  const { storage, data, item, values } = setup('package');
  const preview = previewDemoPrice(owner, 'package', item.id, values, storage);
  const saved = publishDemoPrice(owner, preview, 'op-package', storage);
  assert.deepEqual(saved.items, data.items);
  assert.ok(!('packageActivatedAt' in saved.versions.at(-1)));
});
test('stale previews, foreign branches and invalid record combinations are rejected', () => {
  const { storage, item, values } = setup();
  assert.throws(() =>
    previewDemoPrice(owner, 'doctor', item.id, { ...values, branchId: 'foreign' }, storage)
  );
  const preview = previewDemoPrice(owner, 'doctor', item.id, values, storage);
  publishDemoPrice(owner, preview, 'first', storage);
  assert.throws(() => publishDemoPrice(owner, preview, 'second', storage));
  const bed = setup('bed');
  assert.throws(() =>
    previewDemoPrice(owner, 'bed', bed.item.id, { ...bed.values, bedType: 'Private' }, bed.storage)
  );
});
test('notification read and clear persist without deleting pricing or audit history', () => {
  const { storage, item, values } = setup();
  const saved = publishDemoPrice(
    owner,
    previewDemoPrice(owner, 'doctor', item.id, values, storage),
    'notice-test',
    storage
  );
  const id = saved.notifications[0].id;
  updateDemoNotifications(owner, 'read', id, storage);
  assert.equal(readWorkspace(owner, storage).notifications[0].read, true);
  const cleared = updateDemoNotifications(owner, 'clear-all', undefined, storage);
  assert.equal(cleared.notifications[0].cleared, true);
  assert.equal(cleared.history.length, 1);
  assert.equal(cleared.versions.length, saved.versions.length);
  assert.throws(() => updateDemoNotifications(owner, 'read', 'foreign', storage));
});
test('role and tenant isolation reject foreign workspaces', () => {
  const { storage, data } = setup();
  assert.throws(() => readWorkspace({ ...owner, role: 'RECEPTIONIST' }, storage));
  const other = { ...owner, organizationId: 'other' };
  storage.setItem(workspaceKey(other), JSON.stringify(data));
  assert.throws(() => readWorkspace(other, storage));
});
test('malformed and incomplete workspaces are preserved', () => {
  const { storage, data } = setup();
  storage.setItem(workspaceKey(owner), '{bad');
  assert.throws(() => readWorkspace(owner, storage));
  assert.equal(storage.getItem(workspaceKey(owner)), '{bad');
  data.versions = [];
  storage.setItem(workspaceKey(owner), JSON.stringify(data));
  assert.throws(() => readWorkspace(owner, storage));
});
test('storage failures do not report successful publishing', () => {
  const { storage, item, values } = setup();
  const preview = previewDemoPrice(owner, 'doctor', item.id, values, storage);
  storage.setItem = () => {
    throw new Error('Quota exceeded');
  };
  assert.throws(() => publishDemoPrice(owner, preview, 'quota-test', storage), /Quota/);
});
test('backend adapters use confirmed paths and fail without authenticated connection', async () => {
  await assert.rejects(ownerBackendApi.dashboard(null), /Authenticated/);
  const calls = [];
  const api = {
    get: async (path, options) => {
      calls.push([path, options]);
      return { data: { success: true, data: { content: [] } } };
    },
    post: async (path) => {
      calls.push([path]);
      return { data: { success: true, data: {} } };
    },
  };
  await ownerBackendApi.reports(api, { periodStart: today() });
  await ownerBackendApi.notificationAction(api, 'read', 'real-id');
  await ownerBackendApi.cancelVersion(api, 'version-id');
  assert.equal(calls[0][0], '/api/v1/owner/reports');
  assert.equal(calls[1][0], '/api/v1/notifications/real-id/read');
  assert.equal(calls[2][0], '/api/v1/owner/pricing/versions/version-id/cancel');
});
