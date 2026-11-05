import test from 'node:test';
import assert from 'node:assert/strict';

import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';
import {
  getAdminReplacement, startAdminReplacement, completeAdminHandover,
  replacementEligibility, cancelAdminReplacement, expireAdminReplacements,
  assertOnboardingAdminAccess, acceptAdminReplacementInvitation,
} from './adminReplacementDemoService.js';

process.env.NODE_ENV = 'test';
const KEY = hospitalOnboardingStorageKey();
const NOW = Date.parse('2026-11-03T00:00:00Z');
const context = { authenticated: true, role: 'HOSPITAL_OWNER', hospitalId: 'HOSP-A', organizationId: 'ORG-A', ownerId: 'OWNER-A' };
const values = { name: 'Incoming Admin', email: 'incoming@example.test', reason: 'Planned transition', reasonDetails: 'Current administrator is moving to a different role.', confirmed: true };

function fixture() {
  const map = new Map();
  const storage = { getItem: (key) => map.get(key) ?? null, setItem: (key, value) => map.set(key, value), removeItem: (key) => map.delete(key) };
  const branch = (branchId, adminId) => ({
    branchId, draftId: `DRAFT-${branchId}`, name: branchId, plan: 'professional',
    admin: { id: adminId, name: 'Outgoing Admin', email: `${adminId}@example.test`, status: 'ACTIVE', firstLoginAt: '2026-10-01T00:00:00Z' },
    subscription: { id: `SUB-${branchId}`, plan: 'professional', status: 'ACTIVE', startedAt: '2026-10-01T00:00:00Z', expiresAt: '2027-10-01T00:00:00Z', usage: { visits: 222 }, renewalHistory: [{ id: 'RENEW-1' }], billingHistory: [{ id: 'BILL-1', amount: 9999 }] },
  });
  const state = { version: 1, hospitals: [{ id: 'HOSP-A', organizationId: 'ORG-A', ownerReferenceId: 'OWNER-A', ownerAccount: { status: 'ACTIVE' }, hospitalName: 'Demo Hospital', registeredBranches: [branch('BR-A', 'ADMIN-OLD'), branch('BR-B', 'ADMIN-OTHER')] }] };
  storage.setItem(KEY, JSON.stringify(state));
  storage.setItem('hms-super-admin-branch-workflow-v1', JSON.stringify({ requests: ['BR-A', 'BR-B'].map((branchId) => ({ hospitalId: 'HOSP-A', organizationId: 'ORG-A', onboardingBranchId: `DRAFT-${branchId}`, authorization: { status: 'AUTHORIZED' } })) }));
  const getBranch = (branchId = 'BR-A') => readHospitalOnboarding(storage).hospitals[0].registeredBranches.find((item) => item.branchId === branchId);
  return { storage, getBranch };
}
function start(storage, overrides = {}) { return startAdminReplacement(context, 'BR-A', { ...values, ...overrides }, storage, NOW); }
function location(replacement) { return { hospitalId: 'HOSP-A', organizationId: 'ORG-A', branchId: 'BR-A', replacementId: replacement.id, invitationId: replacement.invitation.id }; }
function ready(storage) { return acceptAdminReplacementInvitation(location(start(storage)), storage, NOW + 1); }
function handover(storage, replacement, overrides = {}, options = {}) {
  return completeAdminHandover(context, 'BR-A', replacement.id, { expectedVersion: replacement.version, confirmed: true, phrase: 'CONFIRM', attemptId: 'ATTEMPT-1', ...overrides }, storage, { now: NOW + 2, ...options });
}
function cancel(storage, replacement, overrides = {}) {
  return cancelAdminReplacement(context, 'BR-A', replacement.id, { expectedVersion: replacement.version, confirmed: true, phrase: 'CANCEL', reason: 'Plans changed', details: 'The planned staffing transition has been deferred.', ...overrides }, storage, NOW + 2);
}
function adminSession(adminId, branchId = 'BR-A') { return { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'HOSP-A', organizationId: 'ORG-A', branchId, adminId }; }

test('authorized Owner starts a scoped request and pending invitation without changing the ACTIVE assignment', () => {
  const { storage, getBranch } = fixture();
  const before = getBranch();
  const replacement = start(storage);
  assert.equal(replacement.status, 'INVITATION_PENDING');
  assert.equal(replacement.outgoingAdminId, 'ADMIN-OLD');
  assert.equal(replacement.incomingAdmin, null);
  assert.deepEqual(getBranch().admin, before.admin);
  assert.deepEqual(getBranch().subscription, before.subscription);
  assert.equal(replacement.auditHistory.length, 2);
});

for (const [name, invalid] of [
  ['unauthenticated Owner', { authenticated: false }],
  ['wrong role', { role: 'SUPER_ADMIN' }],
  ['wrong Owner', { ownerId: 'OWNER-OTHER' }],
  ['cross-organization Owner', { organizationId: 'ORG-OTHER' }],
  ['wrong hospital', { hospitalId: 'HOSP-OTHER' }],
]) test(`${name} cannot start a replacement`, () => {
  const { storage } = fixture();
  assert.throws(() => startAdminReplacement({ ...context, ...invalid }, 'BR-A', values, storage, NOW), /authenticated Hospital Owner/);
});

test('wrong branch and unauthorized branch are rejected', () => {
  const { storage } = fixture();
  assert.throws(() => startAdminReplacement(context, 'FOREIGN', values, storage, NOW), /branch is required/);
  storage.setItem('hms-super-admin-branch-workflow-v1', JSON.stringify({ requests: [] }));
  assert.throws(() => start(storage), /not authorized/);
});

test('required fields, incoming identity and confirmation are validated in the service', () => {
  for (const invalid of [{ confirmed: false }, { reason: ' ' }, { reasonDetails: 'short' }, { reasonDetails: 'a'.repeat(1001) }, { name: 'A' }, { email: 'invalid' }, { mobile: 'invalid' }]) {
    const { storage } = fixture();
    assert.throws(() => start(storage, invalid));
  }
});

test('duplicate request and conflicting accounts are blocked', () => {
  const { storage } = fixture();
  start(storage);
  assert.throws(() => start(storage), /existing replacement/);
  const alternate = fixture();
  assert.throws(() => start(alternate.storage, { email: 'ADMIN-OTHER@example.test' }), /conflicts/);
});

test('incoming Admin has no active branch access during invitation or after READY account setup', () => {
  const { storage, getBranch } = fixture();
  const replacement = start(storage);
  assert.throws(() => assertOnboardingAdminAccess(adminSession(replacement.incomingAdminId), storage), /access denied/);
  const accepted = acceptAdminReplacementInvitation(location(replacement), storage, NOW + 1);
  assert.equal(accepted.incomingAdmin.status, 'READY');
  assert.equal(accepted.incomingAdmin.branchEligibility, 'PENDING');
  assert.equal(accepted.status, 'READY_FOR_HANDOVER');
  assert.equal(getBranch().admin.id, 'ADMIN-OLD');
  assert.throws(() => assertOnboardingAdminAccess(adminSession(accepted.incomingAdminId), storage), /access denied/);
  assert.equal(assertOnboardingAdminAccess(adminSession('ADMIN-OLD'), storage).branchId, 'BR-A');
});

test('invitation identities, organization, branch and replacement must match', () => {
  const { storage } = fixture();
  const replacement = start(storage);
  for (const invalid of [{ invitationId: 'INVALID' }, { organizationId: 'FOREIGN' }, { branchId: 'BR-B' }, { replacementId: 'INVALID' }])
    assert.throws(() => acceptAdminReplacementInvitation({ ...location(replacement), ...invalid }, storage, NOW + 1), /invalid/);
});

test('expired invitation cannot create an account and expiry history/notifications persist once', () => {
  const { storage, getBranch } = fixture();
  const replacement = start(storage);
  assert.throws(() => acceptAdminReplacementInvitation(location(replacement), storage, NOW + 8 * 86400000), /expired/);
  const count = readHospitalOnboarding(storage).notifications.length;
  expireAdminReplacements(storage, NOW + 9 * 86400000);
  assert.equal(readHospitalOnboarding(storage).notifications.length, count);
  assert.equal(getBranch().replacements[0].status, 'EXPIRED');
  assert.equal(getBranch().admin.id, 'ADMIN-OLD');
});

test('handover requires fresh version, explicit checkbox and exact confirmation phrase', () => {
  const { storage } = fixture();
  const replacement = ready(storage);
  for (const invalid of [{ confirmed: false }, { phrase: 'confirm' }, { phrase: '' }, { attemptId: '' }, { expectedVersion: 0 }])
    assert.throws(() => handover(storage, replacement, invalid));
});

test('handover switches exactly one ACTIVE assignment, revokes old access, preserves every subscription field and other branches', () => {
  const { storage, getBranch } = fixture();
  const original = getBranch();
  const other = getBranch('BR-B');
  const replacement = ready(storage);
  const result = handover(storage, replacement);
  const branch = getBranch();
  assert.equal(result.status, 'HANDOVER_COMPLETED');
  assert.equal(branch.admin.id, replacement.incomingAdminId);
  assert.equal(branch.admin.status, 'ACTIVE');
  assert.equal(branch.adminHistory[0].id, 'ADMIN-OLD');
  assert.equal(branch.adminHistory[0].status, 'REVOKED');
  assert.deepEqual(branch.subscription, original.subscription);
  assert.equal(branch.plan, original.plan);
  assert.deepEqual(getBranch('BR-B'), other);
  assert.throws(() => assertOnboardingAdminAccess(adminSession('ADMIN-OLD'), storage), /access denied/);
  assert.equal(assertOnboardingAdminAccess(adminSession(replacement.incomingAdminId), storage).branchId, 'BR-A');
  assert.equal(assertOnboardingAdminAccess(adminSession('ADMIN-OTHER', 'BR-B'), storage).branchId, 'BR-B');
  assert.throws(() => assertOnboardingAdminAccess(adminSession(replacement.incomingAdminId, 'BR-B'), storage), /access denied/);
});

test('subscription changes or outgoing assignment changes invalidate a stale handover', () => {
  for (const change of ['subscription', 'assignment']) {
    const { storage } = fixture();
    const replacement = ready(storage);
    const state = readHospitalOnboarding(storage);
    const branch = state.hospitals[0].registeredBranches[0];
    if (change === 'subscription') branch.subscription.usage.visits += 1;
    else branch.admin.id = 'DIFFERENT';
    storage.setItem(KEY, JSON.stringify(state));
    assert.throws(() => handover(storage, replacement), /changed/);
  }
});

test('pre-commit failure verifies rollback, preserves outgoing Admin, and permits only a fresh manual RETRY', () => {
  const { storage, getBranch } = fixture();
  const original = getBranch();
  const replacement = ready(storage);
  const failed = handover(storage, replacement, {}, { failureMode: 'precommit' });
  assert.equal(failed.status, 'READY_FOR_HANDOVER');
  assert.equal(failed.attemptHistory[0].status, 'FAILED');
  assert.equal(failed.attemptHistory[0].rollbackVerified, true);
  assert.deepEqual(getBranch().admin, original.admin);
  assert.deepEqual(getBranch().subscription, original.subscription);
  assert.equal(failed.incomingAdmin.status, 'READY');
  assert.throws(() => handover(storage, failed, { attemptId: 'ATTEMPT-2' }), /RETRY/);
  const completed = handover(storage, failed, { attemptId: 'ATTEMPT-2', phrase: 'RETRY' });
  assert.equal(completed.status, 'HANDOVER_COMPLETED');
  const snapshot = storage.getItem(KEY);
  const repeated = handover(storage, failed, { attemptId: 'ATTEMPT-2', phrase: 'RETRY' });
  assert.equal(repeated.status, 'HANDOVER_COMPLETED');
  assert.equal(storage.getItem(KEY), snapshot);
});

test('write failure before commit leaves old assignment and records a verified failed attempt when storage recovers', () => {
  const { storage, getBranch } = fixture();
  const replacement = ready(storage);
  const underlying = storage.setItem;
  let fail = true;
  storage.setItem = (key, value) => { if (key === KEY && fail) { fail = false; throw new Error('Storage temporarily unavailable'); } underlying(key, value); };
  const failed = handover(storage, replacement);
  assert.equal(failed.attemptHistory[0].status, 'FAILED');
  assert.equal(getBranch().admin.id, 'ADMIN-OLD');
});

test('exception after a confirmed write does not roll back the committed handover', () => {
  const { storage, getBranch } = fixture();
  const replacement = ready(storage);
  const underlying = storage.setItem;
  let fail = true;
  storage.setItem = (key, value) => { underlying(key, value); if (key === KEY && fail) { fail = false; throw new Error('Post-write failure'); } };
  const result = handover(storage, replacement);
  assert.equal(result.status, 'HANDOVER_COMPLETED');
  assert.equal(getBranch().admin.id, replacement.incomingAdminId);
});

test('cancellation before acceptance revokes the invitation without deactivating outgoing Admin', () => {
  const { storage, getBranch } = fixture();
  const original = getBranch();
  const replacement = start(storage);
  const result = cancel(storage, replacement);
  assert.equal(result.status, 'CANCELLED');
  assert.equal(result.invitation.status, 'REVOKED');
  assert.equal(result.incomingAdmin, null);
  assert.deepEqual(getBranch().admin, original.admin);
  assert.deepEqual(getBranch().subscription, original.subscription);
  assert.throws(() => acceptAdminReplacementInvitation(location(replacement), storage, NOW + 3), /revoked/);
});

test('cancellation after setup retains the READY account but removes pending branch eligibility', () => {
  const { storage, getBranch } = fixture();
  const original = getBranch();
  const replacement = ready(storage);
  const result = cancel(storage, replacement);
  assert.equal(result.incomingAdmin.id, replacement.incomingAdminId);
  assert.equal(result.incomingAdmin.status, 'READY');
  assert.equal(result.incomingAdmin.branchEligibility, 'REMOVED');
  assert.equal(getBranch().admin.id, 'ADMIN-OLD');
  assert.deepEqual(getBranch().subscription, original.subscription);
  assert.throws(() => assertOnboardingAdminAccess(adminSession(result.incomingAdminId), storage), /access denied/);
});

test('cancellation requires confirmation, phrase and details, and cannot follow a completed handover', () => {
  const { storage } = fixture();
  const replacement = ready(storage);
  for (const invalid of [{ confirmed: false }, { phrase: 'cancel' }, { reason: '' }, { details: 'short' }]) assert.throws(() => cancel(storage, replacement, invalid));
  const completed = handover(storage, replacement);
  assert.throws(() => cancel(storage, completed), /pending replacement/);
});

test('uncertain handover outcome blocks retry and cancellation while preserving assignment/subscription', () => {
  const { storage, getBranch } = fixture();
  const original = getBranch();
  const replacement = ready(storage);
  const unresolved = handover(storage, replacement, {}, { failureMode: 'uncertain' });
  assert.equal(unresolved.status, 'RECOVERY_REQUIRED');
  assert.throws(() => handover(storage, unresolved, { attemptId: 'NEW' }), /not ready/);
  assert.throws(() => cancel(storage, unresolved), /pending replacement/);
  assert.deepEqual(getBranch().admin, original.admin);
  assert.deepEqual(getBranch().subscription, original.subscription);
});

test('notifications are persisted with stable IDs, recipient scope and no refresh duplication', () => {
  const { storage } = fixture();
  const replacement = ready(storage);
  const state = readHospitalOnboarding(storage);
  const notices = state.notifications;
  assert.equal(new Set(notices.map((item) => item.id)).size, notices.length);
  assert.ok(notices.every((item) => item.organizationId === 'ORG-A' && item.branchId === 'BR-A'));
  assert.ok(notices.some((item) => item.recipientId === 'OWNER-A' && item.eventType === 'INCOMING_ADMIN_READY'));
  getAdminReplacement(location(replacement), storage);
  assert.equal(readHospitalOnboarding(storage).notifications.length, notices.length);
});

test('replacement eligibility explains inactive branch, unresolved request and invalid Owner', () => {
  const { storage } = fixture();
  assert.equal(replacementEligibility(context, 'BR-A', storage).eligible, true);
  assert.equal(replacementEligibility({ ...context, authenticated: false }, 'BR-A', storage).eligible, false);
  start(storage);
  assert.match(replacementEligibility(context, 'BR-A', storage).reason, /existing replacement/);
});

test('invitation cannot accept a mismatched incoming identity even when invitation ID matches', () => {
  const { storage } = fixture();
  const replacement = start(storage);
  const state = readHospitalOnboarding(storage);
  state.hospitals[0].registeredBranches[0].replacements[0].invitation.email = 'tampered@example.test';
  storage.setItem(KEY, JSON.stringify(state));
  assert.throws(() => acceptAdminReplacementInvitation(location(replacement), storage, NOW + 1), /invalid/);
});

test('fresh handover validation rejects an incoming account assigned elsewhere after setup', () => {
  const { storage } = fixture();
  const replacement = ready(storage);
  const state = readHospitalOnboarding(storage);
  state.hospitals[0].registeredBranches[1].admin.id = replacement.incomingAdminId;
  storage.setItem(KEY, JSON.stringify(state));
  assert.throws(() => handover(storage, replacement), /conflicting active/);
});

test('uncertain post-commit read creates a recovery fence without undoing the assignment switch', () => {
  const { storage, getBranch } = fixture();
  const replacement = ready(storage);
  const get = storage.getItem;
  const set = storage.setItem;
  let failRead = false;
  storage.setItem = (key, value) => { set(key, value); if (key === KEY) failRead = true; };
  storage.getItem = (key) => { if (key === KEY && failRead) { failRead = false; throw new Error('Read unavailable'); } return get(key); };
  assert.throws(() => handover(storage, replacement), /RECOVERY_REQUIRED/);
  assert.equal(getBranch().admin.id, replacement.incomingAdminId);
  assert.equal(getAdminReplacement(location(replacement), storage).status, 'RECOVERY_REQUIRED');
  assert.equal(replacementEligibility(context, 'BR-A', storage).eligible, false);
  assert.throws(() => handover(storage, replacement, { attemptId: 'ATTEMPT-NEW', phrase: 'RETRY' }), /RECOVERY_REQUIRED/);
  assert.throws(() => cancel(storage, replacement), /RECOVERY_REQUIRED/);
});

test('production callers cannot use test failure injection', () => {
  const { storage } = fixture();
  const replacement = ready(storage);
  process.env.NODE_ENV = 'production';
  try { assert.throws(() => handover(storage, replacement, {}, { failureMode: 'precommit' }), /restricted to test/); }
  finally { process.env.NODE_ENV = 'test'; }
});

test('invalid expiry fails closed and a new request may follow a genuinely expired unused invitation', () => {
  const { storage, getBranch } = fixture();
  const replacement = start(storage);
  const state = readHospitalOnboarding(storage);
  state.hospitals[0].registeredBranches[0].replacements[0].invitation.expiresAt = 'invalid';
  storage.setItem(KEY, JSON.stringify(state));
  assert.throws(() => acceptAdminReplacementInvitation(location(replacement), storage, NOW + 1), /expired/);
  const next = start(storage, { email: 'next@example.test' });
  assert.equal(next.status, 'INVITATION_PENDING');
  assert.equal(getBranch().admin.id, 'ADMIN-OLD');
  assert.equal(getBranch().replacements.length, 2);
});

test('a changed READY account identity cannot be activated at handover', () => {
  const { storage, getBranch } = fixture();
  const replacement = ready(storage);
  const state = readHospitalOnboarding(storage);
  state.hospitals[0].registeredBranches[0].replacements[0].incomingAdmin.id = 'ADMIN-FOREIGN';
  storage.setItem(KEY, JSON.stringify(state));
  assert.throws(() => handover(storage, replacement), /identity/);
  assert.equal(getBranch().admin.id, 'ADMIN-OLD');
});

test('legacy accepted initial invitation remains bound to the outgoing identity after handover', () => {
  const { storage, getBranch } = fixture();
  const state = readHospitalOnboarding(storage);
  state.hospitals[0].registeredBranches[0].adminInvitation = {
    id: 'LEGACY-INITIAL-INV', status: 'ACCEPTED', name: 'Outgoing Admin', email: 'ADMIN-OLD@example.test',
  };
  storage.setItem(KEY, JSON.stringify(state));
  const replacement = ready(storage);
  assert.equal(getBranch().adminInvitation.adminId, 'ADMIN-OLD');
  handover(storage, replacement);
  assert.equal(getBranch().adminInvitation.adminId, 'ADMIN-OLD');
  assert.notEqual(getBranch().adminInvitation.adminId, getBranch().admin.id);
  assert.throws(() => assertOnboardingAdminAccess(adminSession(getBranch().adminInvitation.adminId), storage), /access denied/);
});
