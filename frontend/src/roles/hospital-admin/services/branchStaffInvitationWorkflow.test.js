import test from 'node:test';
import assert from 'node:assert/strict';

import { createBranchStaff, listBranchStaffAudit, approveBranchStaffReview, submitBranchStaffForReview, issueBranchStaffDemoInvitation, acceptBranchStaffDemoInvitation } from './branchStaffDemoService.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'h1', organizationId: 'o1', branchId: 'b1', adminId: 'a1' };
const onboarding = { version: 1, hospitals: [{ id: 'h1', organizationId: 'o1', registeredBranches: [{ branchId: 'b1', admin: { id: 'a1', status: 'ACTIVE' } }] }] };
function storage() { const map = new Map([['hms-super-admin-hospital-onboarding:v1', JSON.stringify(onboarding)]]); return { getItem: (k) => map.get(k) || null, setItem: (k, v) => map.set(k, v) }; }
function setup() { const store = storage(); const draft = createBranchStaff(session, { name: 'Demo Doctor', email: 'doctor@example.org', role: 'DOCTOR' }, store); const pending = submitBranchStaffForReview(session, draft.id, draft.version, store); return { store, pending }; }
test('review, invite, accept demo lifecycle with audit', () => {
 const { store, pending } = setup();
 const approved = approveBranchStaffReview(session, pending.id, pending.version, store);
 const invited = issueBranchStaffDemoInvitation(session, approved.id, approved.version, store);
 assert.equal(invited.status, 'INVITED');
 assert.throws(() => acceptBranchStaffDemoInvitation(session, invited.id, 'wrong', invited.email, invited.version, store), /mismatch/);
 const accepted = acceptBranchStaffDemoInvitation(session, invited.id, invited.invitation.id, invited.email, invited.version, store);
 assert.equal(accepted.status, 'ACCEPTED_DEMO');
 assert.equal(listBranchStaffAudit(session, store).length, 5);
 assert.throws(() => acceptBranchStaffDemoInvitation(session, invited.id, invited.invitation.id, invited.email, invited.version, store), /Stale/);
});
test('cannot invite without review approval and rejects stale approval', () => {
 const { store, pending } = setup();
 assert.throws(() => issueBranchStaffDemoInvitation(session, pending.id, pending.version, store), /approved/);
 const approved = approveBranchStaffReview(session, pending.id, pending.version, store);
 assert.throws(() => approveBranchStaffReview(session, approved.id, pending.version, store), /Stale/);
});
test('another branch cannot approve or issue invitation', () => {
 const { store, pending } = setup();
 assert.throws(() => approveBranchStaffReview({ ...session, branchId: 'b2' }, pending.id, pending.version, store));
});
