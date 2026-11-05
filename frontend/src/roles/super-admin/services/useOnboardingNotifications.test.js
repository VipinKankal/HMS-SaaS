import test from 'node:test';
import assert from 'node:assert/strict';

import { scopedOnboardingNotifications } from './useOnboardingNotifications.js';

const hospital = {
  id: 'H', organizationId: 'ORG', ownerReferenceId: 'O', ownerAccount: { status: 'ACTIVE' },
  registeredBranches: [
    { branchId: 'B1', admin: { id: 'NEW', status: 'ACTIVE' }, adminHistory: [{ id: 'OLD' }] },
    { branchId: 'B2', admin: { id: 'OTHER', status: 'ACTIVE' } },
  ],
};
const notification = (id, recipient, recipientId, branchId) => ({
  id, recipient, recipientId, branchId, organizationId: 'ORG', hospitalId: 'H', title: id,
});
const state = { hospitals: [hospital], notifications: [
  notification('n1', 'HOSPITAL_ADMIN', 'NEW', 'B1'),
  notification('n2', 'HOSPITAL_ADMIN', 'OLD', 'B1'),
  notification('n3', 'HOSPITAL_ADMIN', 'NEW', 'B2'),
  notification('n4', 'HOSPITAL_OWNER', 'O', 'B2'),
  { ...notification('n5', 'HOSPITAL_ADMIN', 'NEW', 'B1'), organizationId: 'OTHER' },
] };
const ctx = (role, more = {}) => ({ authenticated: true, role, organizationId: 'ORG', hospitalId: 'H', ...more });
test('active incoming admin only sees current branch notifications', () => {
  assert.deepEqual(scopedOnboardingNotifications(state, ctx('HOSPITAL_ADMIN', { adminId: 'NEW', branchId: 'B1' })).map(x => x.id), ['n1']);
});
test('revoked historical admin cannot see previous inbox', () => {
  assert.deepEqual(scopedOnboardingNotifications(state, ctx('HOSPITAL_ADMIN', { adminId: 'OLD', branchId: 'B1' })), []);
});
test('owner can see own branch notifications across hospital', () => {
  assert.deepEqual(scopedOnboardingNotifications(state, ctx('HOSPITAL_OWNER', { ownerId: 'O' })).map(x => x.id), ['n4']);
});
test('missing authenticated session has no notifications', () => {
  assert.deepEqual(scopedOnboardingNotifications(state, ctx('HOSPITAL_ADMIN', { authenticated: false, adminId: 'NEW', branchId: 'B1' })), []);
});
