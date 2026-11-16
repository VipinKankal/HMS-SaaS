import test from 'node:test';
import assert from 'node:assert/strict';

import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';
import { reviewPendingTask, pendingTaskReviews, registerPendingTaskFromSource } from './pendingTaskRecoveryDemoService.js';

const key = hospitalOnboardingStorageKey(); const admin = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'H', organizationId: 'O', branchId: 'B', adminId: 'A' };
function fixture() { const data = new Map(); const storage = { getItem: (name) => data.get(name) || null, setItem: (name, value) => data.set(name, value) }; const task = { id: 'T', organizationId: 'O', branchId: 'B', category: 'STAFF_INVITATION', status: 'PENDING', originalCreatorId: 'CREATOR', history: [], version: 1 }; storage.setItem(key, JSON.stringify({ version: 1, hospitals: [{ id: 'H', organizationId: 'O', ownerReferenceId: 'OWNER', ownerAccount: { status: 'ACTIVE' }, registeredBranches: [{ branchId: 'B', admin: { id: 'A', status: 'ACTIVE' }, subscription: { id: 'S', status: 'ACTIVE', startedAt: 'x' }, pendingTaskReviews: [task] }, { branchId: 'B2', admin: { id: 'A2', status: 'ACTIVE' } }] }] })); return { storage, task: () => readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].pendingTaskReviews[0] }; }
test('retrieval is branch scoped and requires an ACTIVE authorized Admin', () => { const { storage } = fixture(); assert.equal(pendingTaskReviews(admin, storage).length, 1); assert.throws(() => pendingTaskReviews({ ...admin, branchId: 'B2' }, storage), /access denied/); assert.throws(() => pendingTaskReviews({ ...admin, authenticated: false }, storage), /access/); });
test('individual review preserves task identity and never approves work', () => { const { storage, task } = fixture(); reviewPendingTask(admin, 'T', 'ACCEPT', { confirmed: true, reason: 'Review responsibility', expectedVersion: 1 }, storage); assert.equal(task().status, 'RESPONSIBILITY_ACCEPTED'); assert.equal(task().currentResponsibleAdminId, 'A'); assert.notEqual(task().status, 'APPROVED'); assert.equal(task().history.length, 1); });
test('invalid and under-review actions preserve audit and calculate overdue', () => { const { storage, task } = fixture(); reviewPendingTask(admin, 'T', 'REVIEW', { confirmed: true, reason: 'Need evidence', followUpAt: '2020-01-01T00:00:00.000Z', expectedVersion: 1 }, storage); assert.equal(pendingTaskReviews(admin, storage, Date.now())[0].overdue, true); reviewPendingTask(admin, 'T', 'INVALID', { confirmed: true, reason: 'Expired request', expectedVersion: 2 }, storage); assert.equal(task().status, 'INVALID'); assert.equal(task().replacementTaskId, null); assert.equal(task().history.length, 2); });
test('stale write rejects without changing the subscription', () => { const { storage } = fixture(); const before = JSON.stringify(readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].subscription); const raw = storage.getItem(key); storage.setItem(key, raw + ' '); assert.throws(() => reviewPendingTask(admin, 'T', 'ACCEPT', { confirmed: true, reason: 'x' }, storage), /Branch State Has Changed/); assert.equal(JSON.stringify(readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].subscription), before); });

test('invalid replacement IDs are rejected without mutation', () => { const { storage, task } = fixture(); assert.throws(() => reviewPendingTask(admin, 'T', 'INVALID', { confirmed: true, reason: 'Expired', replacementTaskId: 'MISSING', expectedVersion: 1 }, storage), /Replacement task/); assert.equal(task().status, 'PENDING'); assert.equal(task().history.length, 0); });
test('invalid follow-up date is rejected without mutation', () => { const { storage, task } = fixture(); assert.throws(() => reviewPendingTask(admin, 'T', 'REVIEW', { confirmed: true, reason: 'Check', followUpAt: 'not-a-date', expectedVersion: 1 }, storage), /valid follow-up/); assert.equal(task().status, 'PENDING'); });

test('valid same-branch replacement is linked without changing the replacement task', () => { const { storage, task } = fixture(); const state = readHospitalOnboarding(storage); state.hospitals[0].registeredBranches[0].pendingTaskReviews.push({ id: 'NEW-T', organizationId: 'O', branchId: 'B', category: 'STAFF_INVITATION', status: 'PENDING', version: 1 }); storage.setItem(key, JSON.stringify(state)); reviewPendingTask(admin, 'T', 'INVALID', { confirmed: true, reason: 'Superseded', replacementTaskId: 'NEW-T', expectedVersion: 1 }, storage); assert.equal(task().replacementTaskId, 'NEW-T'); });

test('verified source record is ingested once, preserves creator and subscription', () => {
  const { storage } = fixture();
  const source = { category: 'ACCESS_REQUEST', sourceId: 'REQ-1', title: 'Pending access request',
    organizationId: 'O', branchId: 'B', originalCreatorId: 'STAFF-1', verified: true, status: 'PENDING' };
  const before = JSON.stringify(readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].subscription);
  const created = registerPendingTaskFromSource(admin, source, storage);
  assert.equal(created.created, true);
  assert.equal(created.originalCreatorId, 'STAFF-1');
  assert.equal(registerPendingTaskFromSource(admin, source, storage).created, false);
  assert.equal(pendingTaskReviews(admin, storage).length, 2);
  assert.equal(JSON.stringify(readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].subscription), before);
});
test('source adapter fails closed for foreign, unverified or completed records', () => {
  const { storage } = fixture();
  const source = { category: 'SHIFT_CHANGE', sourceId: 'S-1', title: 'Shift change',
    organizationId: 'O', branchId: 'B', originalCreatorId: 'STAFF-1', verified: true, status: 'PENDING' };
  assert.throws(() => registerPendingTaskFromSource(admin, { ...source, branchId: 'B2' }, storage), /another branch/);
  assert.throws(() => registerPendingTaskFromSource(admin, { ...source, verified: false }, storage), /verified and pending/);
  assert.throws(() => registerPendingTaskFromSource(admin, { ...source, status: 'APPROVED' }, storage), /verified and pending/);
  assert.equal(pendingTaskReviews(admin, storage).length, 1);
});


test('source identity conflicts fail closed without altering the original task', () => {
  const { storage } = fixture();
  const source = { category: 'SHIFT_CHANGE', sourceId: 'SHIFT-9', title: 'Review shift',
    organizationId: 'O', branchId: 'B', originalCreatorId: 'STAFF-1', verified: true, status: 'PENDING' };
  registerPendingTaskFromSource(admin, source, storage);
  const before = storage.getItem(key);
  assert.throws(() => registerPendingTaskFromSource(admin, { ...source, originalCreatorId: 'STAFF-2' }, storage), /identity conflict/);
  assert.throws(() => registerPendingTaskFromSource(admin, { ...source, title: 'Different request' }, storage), /identity conflict/);
  assert.equal(storage.getItem(key), before);
});
