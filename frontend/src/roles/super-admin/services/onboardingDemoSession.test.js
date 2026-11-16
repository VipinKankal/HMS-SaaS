import test from 'node:test';
import assert from 'node:assert/strict';

import { scopedOnboardingNotifications } from './useOnboardingNotifications.js';
import { readOnboardingSession, writeOnboardingSession, onboardingOwnerSessionKey } from './onboardingDemoSession.js';

const owner = { authenticated: true, role: 'HOSPITAL_OWNER', ownerId: 'OWNER-1', hospitalId: 'HOSP-1', organizationId: 'ORG-1' };
const admin = { authenticated: true, role: 'HOSPITAL_ADMIN', adminId: 'ADMIN-1', hospitalId: 'HOSP-1', organizationId: 'ORG-1', branchId: 'BRANCH-1' };
const row = (id, changes = {}) => ({ id, recipient: owner.role, recipientId: owner.ownerId, hospitalId: owner.hospitalId, organizationId: owner.organizationId, branchId: 'BRANCH-1', ...changes });
const state = () => ({ hospitals: [{ id: 'HOSP-1', organizationId: 'ORG-1', ownerReferenceId: 'OWNER-1', ownerAccount: { status: 'ACTIVE' }, registeredBranches: [{ branchId: 'BRANCH-1', admin: { id: 'ADMIN-1', status: 'ACTIVE' } }, { branchId: 'BRANCH-2', admin: { id: 'ADMIN-2', status: 'ACTIVE' } }] }], notifications: [] });

test('onboarding sessions require explicit authenticated role and stable identities', () => {
  const data = new Map();
  const storage = { getItem: (key) => data.get(key) || null, setItem: (key, value) => data.set(key, value) };
  assert.equal(readOnboardingSession(owner.role, storage), null);
  writeOnboardingSession(owner.role, owner, storage);
  assert.deepEqual(readOnboardingSession(owner.role, storage), owner);
  storage.setItem(onboardingOwnerSessionKey, JSON.stringify({ ...owner, authenticated: false }));
  assert.equal(readOnboardingSession(owner.role, storage), null);
  storage.setItem(onboardingOwnerSessionKey, '{broken');
  assert.equal(readOnboardingSession(owner.role, storage), null);
});

test('owner inbox excludes other owners, organizations, hospitals, roles and branches', () => {
  const data = state();
  data.notifications = [row('allowed'), row('other-owner', { recipientId: 'OWNER-2' }), row('other-org', { organizationId: 'ORG-2' }), row('other-hospital', { hospitalId: 'HOSP-2' }), row('other-role', { recipient: 'HOSPITAL_ADMIN' }), row('foreign-branch', { branchId: 'BRANCH-X' })];
  assert.deepEqual(scopedOnboardingNotifications(data, owner).map((item) => item.id), ['allowed']);
  data.hospitals[0].ownerAccount.status = 'READY';
  assert.deepEqual(scopedOnboardingNotifications(data, owner), []);
});

test('admin inbox is bound to exact account and branch', () => {
  const data = state();
  data.notifications = [row('allowed', { recipient: admin.role, recipientId: admin.adminId }), row('other-branch', { recipient: admin.role, recipientId: admin.adminId, branchId: 'BRANCH-2' })];
  assert.deepEqual(scopedOnboardingNotifications(data, admin).map((item) => item.id), ['allowed']);
  assert.deepEqual(scopedOnboardingNotifications(data, { ...admin, adminId: 'UNKNOWN' }), []);
});
