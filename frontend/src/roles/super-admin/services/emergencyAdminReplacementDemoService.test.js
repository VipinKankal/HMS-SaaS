import test from 'node:test';
import assert from 'node:assert/strict';

import { assertOnboardingAdminAccess } from './adminReplacementDemoService.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';
import { updateEmergencyIncident, beginEmergencyRevocation, inviteEmergencyReplacement, activateEmergencyReplacement, acceptEmergencyReplacementInvitation } from './emergencyAdminReplacementDemoService.js';

const KEY = hospitalOnboardingStorageKey(); const NOW = Date.parse('2026-11-03T00:00:00Z');
const owner = { authenticated: true, role: 'HOSPITAL_OWNER', hospitalId: 'HOSP-1', organizationId: 'ORG-1', ownerId: 'OWNER-1' };
const superAdmin = { authenticated: true, role: 'SUPER_ADMIN', adminId: 'SA-1', organizationId: 'ORG-1' };
function fixture() {
  const map = new Map(); const storage = { getItem: (key) => map.get(key) ?? null, setItem: (key, value) => map.set(key, value) };
  const subscription = { id: 'SUB-1', plan: 'Professional', status: 'ACTIVE', startedAt: '2026-01-01T00:00:00Z', expiresAt: '2027-01-01T00:00:00Z', usage: { visits: 4 }, billingHistory: [{ id: 'BILL-1' }] };
  const branch = (branchId, adminId) => ({ branchId, draftId: `DRAFT-${branchId}`, name: branchId, plan: 'Professional', subscription: structuredClone(subscription), admin: { id: adminId, name: adminId, email: `${adminId}@example.test`, status: 'ACTIVE' } });
  storage.setItem(KEY, JSON.stringify({ version: 1, hospitals: [{ id: 'HOSP-1', organizationId: 'ORG-1', ownerReferenceId: 'OWNER-1', ownerAccount: { status: 'ACTIVE' }, hospitalName: 'Demo', registeredBranches: [branch('BR-1', 'ADMIN-1'), branch('BR-2', 'ADMIN-2')] }] }));
  storage.setItem('hms-super-admin-branch-workflow-v1', JSON.stringify({ requests: ['BR-1', 'BR-2'].map((branchId) => ({ hospitalId: 'HOSP-1', organizationId: 'ORG-1', onboardingBranchId: `DRAFT-${branchId}`, authorization: { status: 'AUTHORIZED' } })) }));
  const get = (branchId = 'BR-1') => readHospitalOnboarding(storage).hospitals[0].registeredBranches.find((item) => item.branchId === branchId);
  return { storage, get };
}
function revoke(storage) { return beginEmergencyRevocation(owner, 'BR-1', { reason: 'Security incident', details: 'Immediate revocation is required after a suspected credential compromise.', confirmed: true, phrase: 'REVOKE ACCESS' }, storage, NOW); }
function ready(storage) { const recovery = revoke(storage); inviteEmergencyReplacement(owner, 'BR-1', recovery.id, { name: 'Incoming Admin', email: 'incoming@example.test', confirmed: true }, storage, NOW + 1); acceptEmergencyReplacementInvitation({ hospitalId: 'HOSP-1', organizationId: 'ORG-1', branchId: 'BR-1', recoveryId: recovery.id, invitationId: readHospitalOnboarding(storage).hospitals[0].registeredBranches[0].emergencyRecoveries[0].invitation.id }, storage, NOW + 2); return recovery; }

test('emergency revocation is Owner-scoped, creates independent incident/recovery and preserves subscription', () => {
  const { storage, get } = fixture(); const before = structuredClone(get().subscription); const recovery = revoke(storage); const branch = get();
  assert.equal(branch.admin, null); assert.equal(branch.adminHistory[0].status, 'EMERGENCY_REVOKED'); assert.equal(branch.emergencyRecoveries[0].status, 'ADMIN_VACANT'); assert.deepEqual(branch.subscription, before);
  assert.throws(() => assertOnboardingAdminAccess({ authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'HOSP-1', organizationId: 'ORG-1', branchId: 'BR-1', adminId: 'ADMIN-1' }, storage), /access denied/);
  assert.throws(() => beginEmergencyRevocation({ ...owner, ownerId: 'OTHER' }, 'BR-1', {}, storage, NOW), /authenticated Hospital Owner/);
  assert.equal(recovery.incidentId, readHospitalOnboarding(storage).hospitals[0].emergencyIncidents[0].id);
});

test('invitation setup does not grant access; Owner activation grants exactly one Admin without subscription restart', () => {
  const { storage, get } = fixture(); const recovery = ready(storage); const before = structuredClone(get().subscription); const incomingAdminId = get().emergencyRecoveries[0].incomingAdminId;
  assert.equal(get().admin, null); assert.throws(() => assertOnboardingAdminAccess({ authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'HOSP-1', organizationId: 'ORG-1', branchId: 'BR-1', adminId: incomingAdminId }, storage), /access denied/);
  activateEmergencyReplacement(owner, 'BR-1', recovery.id, { confirmed: true, phrase: 'ACTIVATE' }, storage, NOW + 3);
  assert.equal(get().admin.id, incomingAdminId); assert.equal(get().emergencyRecoveries[0].status, 'ADMIN_ACTIVE'); assert.deepEqual(get().subscription, before); assert.equal(get('BR-2').admin.id, 'ADMIN-2');
});

test('SUPER_ADMIN hold blocks activation, release does not activate, and incident can close while recovery remains open', () => {
  const { storage, get } = fixture(); const recovery = ready(storage); const incidentId = recovery.incidentId;
  updateEmergencyIncident(superAdmin, 'HOSP-1', incidentId, 'APPLY_HOLD', { reason: 'Review credential evidence', confirmed: true }, storage, NOW + 3);
  assert.throws(() => activateEmergencyReplacement(owner, 'BR-1', recovery.id, { confirmed: true, phrase: 'ACTIVATE' }, storage, NOW + 4), /security hold/);
  updateEmergencyIncident(superAdmin, 'HOSP-1', incidentId, 'RELEASE_HOLD', { reason: 'Evidence reviewed', confirmed: true }, storage, NOW + 5);
  assert.equal(get().admin, null);
  updateEmergencyIncident(superAdmin, 'HOSP-1', incidentId, 'CLOSE', { reason: 'Revocation verified and investigation complete', confirmed: true }, storage, NOW + 6);
  assert.equal(readHospitalOnboarding(storage).hospitals[0].emergencyIncidents[0].status, 'CLOSED'); assert.equal(get().emergencyRecoveries[0].status, 'READY_FOR_ACTIVATION');
});

test('emergency revocation suspends a pending Normal Replacement instead of blocking the emergency', () => {
  const { storage, get } = fixture(); const state = readHospitalOnboarding(storage); const branch = state.hospitals[0].registeredBranches[0];
  branch.replacements = [{ id: 'NORMAL-PENDING', status: 'READY_FOR_HANDOVER', invitation: { status: 'ACCEPTED' }, incomingAdmin: { id: 'PENDING-ADMIN', branchEligibility: 'PENDING' }, auditHistory: [] }];
  storage.setItem(KEY, JSON.stringify(state)); revoke(storage);
  assert.equal(get().replacements[0].status, 'SUSPENDED_BY_EMERGENCY'); assert.equal(get().replacements[0].incomingAdmin.branchEligibility, 'REMOVED'); assert.equal(get().admin, null);
});
