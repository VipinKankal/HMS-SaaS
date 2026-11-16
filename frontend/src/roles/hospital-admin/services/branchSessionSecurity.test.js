import test from 'node:test';
import assert from 'node:assert/strict';

import { assertSelectedAdminBranch, getAuthorizedAdminBranches } from './branchSessionSecurity.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'h1', organizationId: 'o1', branchId: 'b1', adminId: 'a1' };
function storage(status = 'ACTIVE') {
  const state = { version: 1, hospitals: [{ id: 'h1', organizationId: 'o1', registeredBranches: [
    { branchId: 'b1', name: 'Main', admin: { id: 'a1', status } },
    { branchId: 'b2', name: 'Other', admin: { id: 'a1', status: 'ACTIVE' } },
  ] }] };
  return { getItem: (key) => key === 'hms-super-admin-hospital-onboarding:v1' ? JSON.stringify(state) : null };
}
test('only the authenticated branch appears even if same admin ID exists elsewhere', () => {
  assert.deepEqual(getAuthorizedAdminBranches(session, storage()), [{ branchId: 'b1', name: 'Main' }]);
  assert.throws(() => assertSelectedAdminBranch(session, 'b2', storage()), /denied/);
});
test('revoked admin has no branch access', () => {
  assert.deepEqual(getAuthorizedAdminBranches(session, storage('REVOKED')), []);
  assert.throws(() => assertSelectedAdminBranch(session, 'b1', storage('REVOKED')), /denied/);
});
test('cross-org and unauthenticated sessions have no access', () => {
  assert.deepEqual(getAuthorizedAdminBranches({ ...session, organizationId: 'other' }, storage()), []);
  assert.deepEqual(getAuthorizedAdminBranches({ ...session, authenticated: false }, storage()), []);
});
