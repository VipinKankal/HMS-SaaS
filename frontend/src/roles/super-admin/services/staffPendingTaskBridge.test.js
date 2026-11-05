import test from 'node:test';
import assert from 'node:assert/strict';

import { registerVerifiedStaffPendingTask } from './staffPendingTaskBridge.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'H', organizationId: 'O', branchId: 'B', adminId: 'A' };
function fixture() {
  const data = new Map();
  const storage = { getItem: (k) => data.get(k) || null, setItem: (k,v) => data.set(k,v) };
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify({ version: 1, hospitals: [{ id: 'H', organizationId: 'O', registeredBranches: [{ branchId: 'B', admin: { id: 'A', status: 'ACTIVE' } }] }] }));
  return storage;
}
const record = (category) => ({ id: `id-${category}`, category, title: 'Pending action', creatorId: 'OLD', organizationId: 'O', branchId: 'B', status: 'PENDING', persisted: true });
for (const category of ['STAFF_INVITATION', 'ACCESS_REQUEST', 'SHIFT_CHANGE']) {
  test(`verified ${category} is registered once with creator preserved`, () => {
    const storage = fixture();
    assert.equal(registerVerifiedStaffPendingTask(session, record(category), storage).created, true);
    assert.equal(registerVerifiedStaffPendingTask(session, record(category), storage).created, false);
    const tasks = readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].pendingTaskReviews;
    assert.equal(tasks.length, 1);
    assert.equal(tasks[0].originalCreatorId, 'OLD');
  });
}
test('rejects cross-branch and unpersisted records without mutation', () => {
  const storage = fixture();
  const before = storage.getItem(hospitalOnboardingStorageKey());
  assert.throws(() => registerVerifiedStaffPendingTask(session, { ...record('ACCESS_REQUEST'), branchId: 'OTHER' }, storage), /scope mismatch/);
  assert.throws(() => registerVerifiedStaffPendingTask(session, { ...record('SHIFT_CHANGE'), persisted: false }, storage), /Persisted/);
  assert.equal(storage.getItem(hospitalOnboardingStorageKey()), before);
});
test('rejects resolved and unsupported records', () => {
  const storage = fixture();
  assert.throws(() => registerVerifiedStaffPendingTask(session, { ...record('STAFF_INVITATION'), status: 'ACCEPTED' }, storage), /unresolved/);
  assert.throws(() => registerVerifiedStaffPendingTask(session, record('OTHER'), storage), /Unsupported/);
});
