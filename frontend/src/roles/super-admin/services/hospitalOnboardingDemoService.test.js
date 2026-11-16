import test from 'node:test';
import assert from 'node:assert/strict';

import {
  sendOwnerInvitation,
  getOnboardedHospital,
  acceptOwnerInvitation,
  recordOwnerFirstLogin,
  inviteOnboardingAdmin,
  saveHospitalSetupDraft,
  createHospitalRegistration,
  ownerInvitationEligibility,
  acceptOnboardingAdminInvitation,
  recordOnboardingAdminFirstLogin,
  submitHospitalBranchRegistration,
} from './hospitalOnboardingDemoService.js';

function memoryStorage() {
  const data = new Map();
  return { getItem: (key) => data.get(key) || null, setItem: (key, value) => data.set(key, value) };
}
function values(overrides = {}) {
  return { hospitalName: 'Demo Hospital', hospitalCode: 'DEMO-1', hospitalType: 'GENERAL', officialEmail: 'demo@example.com', contactNumber: '9876543210', address: '1 Demo Road', city: 'Pune', state: 'Maharashtra', pinCode: '411001', ownerName: 'Demo Owner', ownerEmail: 'owner@example.com', country: 'India', ...overrides };
}

test('registers one persistent setup-pending hospital with stable identifiers', () => {
  const storage = memoryStorage();
  const created = createHospitalRegistration(values(), storage);
  const loaded = getOnboardedHospital(created.id, storage);
  assert.equal(loaded.id, created.id);
  assert.equal(loaded.organizationId, created.organizationId);
  assert.equal(loaded.setupStatus, 'SETUP_PENDING');
  assert.equal(loaded.ownerInvitationStatus, 'NOT_SENT');
  assert.throws(() => createHospitalRegistration(values(), storage), /already registered/);
});

test('persists independent multi-branch draft values without creating workflow records', () => {
  const storage = memoryStorage();
  const hospital = createHospitalRegistration(values(), storage);
  const saved = saveHospitalSetupDraft(hospital.id, { activeStep: 2, structure: 'multiple', selectedPlan: 'Basic', mainBranch: { name: 'Main', code: 'MAIN', contact: '9876543210', email: 'main@example.com', address: 'A', city: 'Pune', state: 'Maharashtra', pin: '411001', visitRequired: true }, additionalBranches: [{ id: 'extra-1', name: 'East', code: 'EAST', contact: '9876543210', email: 'east@example.com', address: 'B', city: 'Pune', state: 'Maharashtra', pin: '411001', visitRequired: false, waiverReason: 'Document verification approved', waiverAuthorized: true, plan: 'Basic' }] }, storage);
  assert.equal(saved.setupStatus, 'SETUP_DRAFT_COMPLETE');
  assert.equal(getOnboardedHospital(hospital.id, storage).setupDraft.additionalBranches[0].name, 'East');
  assert.throws(() => saveHospitalSetupDraft(hospital.id, { mainBranch: { code: 'DUP' }, additionalBranches: [{ code: 'DUP' }] }, storage), /unique/);
});

test('registers one branch once and records an authorized site-visit waiver', () => {
  const storage = memoryStorage();
  const originalStorage = globalThis.localStorage;
  const originalWindow = globalThis.window;
  globalThis.localStorage = storage;
  globalThis.window = { dispatchEvent: () => {} };
  const hospital = createHospitalRegistration(values(), storage);
  saveHospitalSetupDraft(hospital.id, {
    activeStep: 1,
    structure: 'single',
    selectedPlan: '',
    mainBranch: {
      id: `${hospital.id}-main`, name: 'Main Branch', code: 'MAIN', contact: '9876543210',
      email: 'branch@example.com', address: '1 Demo Road', city: 'Pune', state: 'Maharashtra',
      pin: '411001', visitRequired: false, waiverReason: 'Remote verification approved', waiverAuthorized: true,
    },
    additionalBranches: [],
  }, storage);
  try {
    const registered = submitHospitalBranchRegistration(hospital.id, storage);
    const repeated = submitHospitalBranchRegistration(hospital.id, storage);
    assert.equal(registered.registeredBranches.length, 1);
    assert.equal(repeated.registeredBranches.length, 1);
    assert.equal(repeated.audit.filter((event) => event.type === 'SITE_VISIT_WAIVER_RECORDED').length, 1);
  } finally {
    globalThis.localStorage = originalStorage;
    globalThis.window = originalWindow;
  }
});

test('owner invitation requires an authorized onboarding branch and owner login is idempotent', () => {
  const storage = memoryStorage();
  const hospital = createHospitalRegistration(values(), storage);
  assert.equal(ownerInvitationEligibility(hospital.id, storage).eligible, false);
  storage.setItem('hms-super-admin-branch-workflow-v1', JSON.stringify({
    requests: [{ id: 'request-1', source: 'SUPER_ADMIN_ONBOARDING', hospitalId: hospital.id, organizationId: hospital.organizationId, branch: 'Main', onboardingBranchId: 'branch-1', authorization: { status: 'AUTHORIZED' } }],
  }));
  const now = Date.now();
  const invited = sendOwnerInvitation(hospital.id, storage, now);
  assert.equal(invited.ownerInvitation.status, 'PENDING');
  assert.throws(() => sendOwnerInvitation(hospital.id, storage, now + 1), /not eligible/);
  const ready = acceptOwnerInvitation(hospital.id, invited.ownerInvitation.id, hospital.organizationId, storage, now + 2);
  const first = recordOwnerFirstLogin(hospital.id, hospital.organizationId, storage, now + 3);
  const repeated = recordOwnerFirstLogin(hospital.id, hospital.organizationId, storage, now + 4);
  assert.equal(ready.ownerAccount.status, 'READY');
  assert.equal(first.ownerAccount.firstLoginAt, repeated.ownerAccount.firstLoginAt);
});

test('authorized branch admin activates its subscription exactly once on first login', () => {
  const storage = memoryStorage();
  const hospital = createHospitalRegistration(values(), storage);
  const data = JSON.parse(storage.getItem('hms-super-admin-hospital-onboarding:v1'));
  data.hospitals[0].ownerAccount = { status: 'ACTIVE', firstLoginAt: new Date().toISOString() };
  data.hospitals[0].registeredBranches = [{ draftId: 'draft-1', branchId: 'branch-1', name: 'Main', code: 'MAIN' }];
  storage.setItem('hms-super-admin-hospital-onboarding:v1', JSON.stringify(data));
  storage.setItem('hms-super-admin-branch-workflow-v1', JSON.stringify({ requests: [{ source: 'SUPER_ADMIN_ONBOARDING', hospitalId: hospital.id, organizationId: hospital.organizationId, onboardingBranchId: 'draft-1', authorization: { status: 'AUTHORIZED' } }] }));
  const invitation = inviteOnboardingAdmin(hospital.id, hospital.organizationId, 'branch-1', { name: 'Admin', email: 'admin@example.com' }, storage);
  const ready = acceptOnboardingAdminInvitation(hospital.id, hospital.organizationId, 'branch-1', invitation.id, storage);
  const admin = ready.registeredBranches[0].admin;
  assert.equal(invitation.adminId, admin.id);
  assert.equal(ready.registeredBranches[0].adminInvitation.adminId, admin.id);
  const active = recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'branch-1', admin.id, storage);
  const repeated = recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'branch-1', admin.id, storage);
  assert.equal(active.registeredBranches[0].subscription.status, 'ACTIVE');
  assert.equal(active.registeredBranches[0].subscription.startedAt, repeated.registeredBranches[0].subscription.startedAt);
});

test('first login cannot bypass authorization or reset subscription history', () => {
  const storage = memoryStorage();
  const hospital = createHospitalRegistration(values(), storage);
  const key = 'hms-super-admin-hospital-onboarding:v1';
  const workflowKey = 'hms-super-admin-branch-workflow-v1';
  const state = JSON.parse(storage.getItem(key));
  state.hospitals[0].ownerAccount = { status: 'ACTIVE', firstLoginAt: '2026-01-01T00:00:00.000Z' };
  state.hospitals[0].registeredBranches = [{ draftId: 'draft-1', branchId: 'branch-1', name: 'Main' }];
  storage.setItem(key, JSON.stringify(state));
  const request = { source: 'SUPER_ADMIN_ONBOARDING', hospitalId: hospital.id, organizationId: hospital.organizationId, onboardingBranchId: 'draft-1', authorization: { status: 'AUTHORIZED' } };
  storage.setItem(workflowKey, JSON.stringify({ requests: [request] }));
  const invitation = inviteOnboardingAdmin(hospital.id, hospital.organizationId, 'branch-1', { name: 'Admin', email: 'admin@example.com' }, storage);
  assert.throws(() => recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'branch-1', invitation.adminId, storage), /not eligible/);
  acceptOnboardingAdminInvitation(hospital.id, hospital.organizationId, 'branch-1', invitation.id, storage);
  const pending = getOnboardedHospital(hospital.id, storage).registeredBranches[0].subscription;
  assert.equal(pending.status, 'ACTIVE_PENDING_START');
  assert.equal(pending.startedAt, null);
  storage.setItem(workflowKey, JSON.stringify({ requests: [{ ...request, authorization: { status: 'PENDING' } }] }));
  assert.throws(() => recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'branch-1', invitation.adminId, storage), /not eligible/);
  storage.setItem(workflowKey, JSON.stringify({ requests: [request] }));
  const active = recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'branch-1', invitation.adminId, storage, Date.parse('2026-02-01T00:00:00Z'));
  const first = active.registeredBranches[0].subscription;
  const repeated = recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'branch-1', invitation.adminId, storage, Date.parse('2026-03-01T00:00:00Z'));
  assert.deepEqual(repeated.registeredBranches[0].subscription, first);
  assert.equal(repeated.audit.filter((event) => event.type === 'BRANCH_SUBSCRIPTION_STARTED').length, 1);
  assert.throws(() => recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'another-branch', invitation.adminId, storage), /not eligible/);
});

test('initial activation refuses missing subscription and mismatched invitation branch', () => {
  const storage = memoryStorage();
  const hospital = createHospitalRegistration(values(), storage);
  const key = 'hms-super-admin-hospital-onboarding:v1';
  const state = JSON.parse(storage.getItem(key));
  state.hospitals[0].registeredBranches = [{ draftId: 'd', branchId: 'b', admin: { id: 'a', status: 'READY', firstLoginAt: null }, adminInvitation: { adminId: 'a', branchId: 'b', status: 'ACCEPTED' } }];
  storage.setItem(key, JSON.stringify(state));
  storage.setItem('hms-super-admin-branch-workflow-v1', JSON.stringify({ requests: [{ source: 'SUPER_ADMIN_ONBOARDING', hospitalId: hospital.id, organizationId: hospital.organizationId, onboardingBranchId: 'd', authorization: { status: 'AUTHORIZED' } }] }));
  assert.throws(() => recordOnboardingAdminFirstLogin(hospital.id, hospital.organizationId, 'b', 'a', storage), /pending-start subscription/);
});
