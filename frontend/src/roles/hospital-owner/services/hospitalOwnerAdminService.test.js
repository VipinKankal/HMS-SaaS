import { test } from 'node:test';
import assert from 'node:assert/strict';

import { ownerDemoContext as owner } from './ownerPortalClient.js';
import { hospitalAdminInvitationSchema } from '../schemas/hospitalAdminInvitationSchema.js';
import {
  adminMetrics,
  filterAdmins,
  loadAdminDemo,
  canInviteAdmin,
  canResendAdmin,
  adminStorageKey,
  inviteAdminDemo,
  resendAdminDemo,
  hospitalOwnerAdminApi,
  DEMO_RESEND_COOLDOWN_MS,
} from './hospitalOwnerAdminService.js';

const memory = () => {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
  };
};
const payload = {
  branchId: 'demo-north',
  fullName: '  Dr. Ananya Rao  ',
  email: '  ANANYA@HOSPITAL.EXAMPLE  ',
};
test('admin demo seeds exactly four branches and derives four KPI counts', () => {
  const store = memory();
  const data = loadAdminDemo(owner, store);
  assert.equal(data.records.length, 4);
  assert.deepEqual(adminMetrics(data.records), { total: 4, active: 2, pending: 1, unassigned: 1 });
  const raw = store.getItem(adminStorageKey(owner));
  assert.deepEqual(loadAdminDemo(owner, store), data);
  assert.equal(store.getItem(adminStorageKey(owner)), raw);
});
test('three-field invitation schema validates, trims and normalizes email', () => {
  assert.equal(Object.keys(hospitalAdminInvitationSchema.shape).length, 3);
  const values = hospitalAdminInvitationSchema.parse(payload);
  assert.equal(values.fullName, 'Dr. Ananya Rao');
  assert.equal(values.email, 'ananya@hospital.example');
  for (const patch of [
    { fullName: '  ' },
    { email: 'bad' },
    { branchId: '' },
    { fullName: 'x'.repeat(201) },
  ])
    assert.equal(hospitalAdminInvitationSchema.safeParse({ ...payload, ...patch }).success, false);
});
test('eligible branch invite pins assignment, hides eligibility and blocks duplicates', () => {
  const store = memory();
  loadAdminDemo(owner, store);
  const data = inviteAdminDemo(owner, payload, store);
  const north = data.records.find((b) => b.branchId === 'demo-north');
  assert.equal(north.branchName, 'North Branch');
  assert.equal(north.admin.email, 'ananya@hospital.example');
  assert.equal(north.invitation.status, 'PENDING');
  assert.equal(canInviteAdmin(north), false);
  assert.equal(north.admin.firstLoginAt, null);
  assert.throws(() => inviteAdminDemo(owner, payload, store));
  assert.equal(adminMetrics(data.records).pending, 2);
});
test('active, pending, ineligible and cross-tenant branches cannot be invited', () => {
  const store = memory();
  const data = loadAdminDemo(owner, store);
  for (const branchId of ['demo-main', 'demo-west', 'other-hospital'])
    assert.throws(() => inviteAdminDemo(owner, { ...payload, branchId }, store));
  data.records.find((r) => r.branchId === 'demo-north').invitationEligible = false;
  store.setItem(adminStorageKey(owner), JSON.stringify(data));
  assert.throws(() => inviteAdminDemo(owner, payload, store));
});
test('email conflicts are case insensitive and do not create another account', () => {
  const store = memory();
  loadAdminDemo(owner, store);
  assert.throws(
    () => inviteAdminDemo(owner, { ...payload, email: 'MEERA@AAROGYA.EXAMPLE' }, store),
    /already/
  );
  assert.equal(adminMetrics(loadAdminDemo(owner, store).records).unassigned, 1);
});
test('resend retains invitation, recipient and branch, enforces cooldown', () => {
  const store = memory();
  const data = loadAdminDemo(owner, store);
  const west = data.records.find((r) => r.branchId === 'demo-west');
  const now = Date.now();
  assert.equal(canResendAdmin(west, now), true);
  const result = resendAdminDemo(owner, west.branchId, west.invitation.id, store, now);
  const resent = result.records.find((r) => r.branchId === west.branchId);
  assert.equal(resent.invitation.id, west.invitation.id);
  assert.equal(resent.admin.email, west.admin.email);
  assert.equal(resent.invitation.resendCount, 1);
  assert.equal(result.records.length, data.records.length);
  assert.throws(
    () => resendAdminDemo(owner, west.branchId, west.invitation.id, store, now + 1),
    /cooldown/
  );
  assert.equal(canResendAdmin(resent, now + DEMO_RESEND_COOLDOWN_MS), true);
  assert.throws(() => resendAdminDemo(owner, 'demo-main', data.records[0].invitation.id, store));
});
test('accepted first-login-pending and expired invitations never permit duplicates', () => {
  const store = memory();
  const data = loadAdminDemo(owner, store);
  const west = data.records.find((r) => r.branchId === 'demo-west');
  west.invitation.status = 'ACCEPTED';
  west.admin.accountStatus = 'PROVISIONED';
  store.setItem(adminStorageKey(owner), JSON.stringify(data));
  assert.equal(canResendAdmin(west), false);
  assert.equal(canInviteAdmin(west), false);
  assert.throws(() => inviteAdminDemo(owner, { ...payload, branchId: west.branchId }, store));
  west.invitation.status = 'EXPIRED';
  assert.equal(canResendAdmin(west), false);
});
test('admin search and status filter combine', () => {
  const records = loadAdminDemo(owner, memory()).records;
  assert.equal(filterAdmins(records, 'PRIYA', 'Invited').length, 1);
  assert.equal(filterAdmins(records, 'west', 'Active').length, 0);
  assert.equal(filterAdmins(records, 'north', 'Not Assigned').length, 1);
});
test('owner scope, corrupt data and unrelated storage are protected', () => {
  const store = memory();
  store.setItem('unrelated', 'keep');
  assert.throws(() => loadAdminDemo({ ...owner, role: 'SUPER_ADMIN' }, store));
  const data = loadAdminDemo(owner, store);
  const other = { ...owner, organizationId: 'other' };
  store.setItem(adminStorageKey(other), JSON.stringify(data));
  assert.throws(() => loadAdminDemo(other, store));
  store.setItem(adminStorageKey(owner), '{bad');
  assert.throws(() => loadAdminDemo(owner, store));
  assert.equal(store.getItem(adminStorageKey(owner)), '{bad');
  assert.equal(store.getItem('unrelated'), 'keep');
});
test('storage write failures are surfaced without success', () => {
  const store = memory();
  loadAdminDemo(owner, store);
  store.setItem = () => {
    throw new Error('Storage unavailable');
  };
  assert.throws(() => inviteAdminDemo(owner, payload, store), /Storage unavailable/);
});
test('API adapters use confirmed routes, existing IDs and server confirmation', async () => {
  const calls = [];
  const api = {
    get: async (url) => {
      calls.push(url);
      return { data: { success: true, data: { locked: true } } };
    },
    post: async (url, body) => {
      calls.push([url, body]);
      return { data: { success: true, data: { id: 'new-server-invitation' } } };
    },
  };
  await hospitalOwnerAdminApi.invitationStatus(api, 'onboarding-1');
  await hospitalOwnerAdminApi.sendInvitation(api, 'onboarding-1', ' ADMIN@EXAMPLE.COM ');
  const result = await hospitalOwnerAdminApi.resendInvitation(api, 'existing-invite');
  assert.equal(calls[0], '/api/v1/owner/onboarding/onboarding-1/invitation');
  assert.deepEqual(calls[1], [
    '/api/v1/owner/onboarding/onboarding-1/invitation',
    { email: 'admin@example.com' },
  ]);
  assert.equal(calls[2][0], '/api/v1/invitations/existing-invite/resend');
  assert.equal(result.id, 'new-server-invitation');
  await assert.rejects(
    hospitalOwnerAdminApi.resendInvitation(
      { post: async () => ({ data: { success: false, message: 'Cooldown' } }) },
      'existing'
    ),
    /Cooldown/
  );
});
