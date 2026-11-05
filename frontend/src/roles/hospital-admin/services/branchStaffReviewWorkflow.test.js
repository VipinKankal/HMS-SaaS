import test from 'node:test';
import assert from 'node:assert/strict';

import { createBranchStaff, listBranchStaffAudit, returnBranchStaffToDraft, submitBranchStaffForReview } from './branchStaffDemoService.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'h1', organizationId: 'o1', branchId: 'b1', adminId: 'a1' };
const onboarding = { version: 1, hospitals: [{ id: 'h1', organizationId: 'o1', registeredBranches: [{ branchId: 'b1', admin: { id: 'a1', status: 'ACTIVE' } }] }] };
function storage() { const map = new Map([['hms-super-admin-hospital-onboarding:v1', JSON.stringify(onboarding)]]); return { getItem: (k) => map.get(k) || null, setItem: (k, v) => map.set(k, v) }; }

test('draft review handoff is audited and version checked', () => {
  const store = storage();
  const record = createBranchStaff(session, { name: 'Demo Doctor', email: 'doctor@example.org', role: 'DOCTOR' }, store);
  const submitted = submitBranchStaffForReview(session, record.id, 1, store);
  assert.equal(submitted.status, 'PENDING_REVIEW');
  assert.throws(() => submitBranchStaffForReview(session, record.id, 1, store), /Stale/);
  assert.throws(() => returnBranchStaffToDraft(session, record.id, 2, 'no', store), /reason/);
  const returned = returnBranchStaffToDraft(session, record.id, 2, 'Needs correction', store);
  assert.equal(returned.status, 'DRAFT');
  assert.equal(listBranchStaffAudit(session, store).length, 3);
});
