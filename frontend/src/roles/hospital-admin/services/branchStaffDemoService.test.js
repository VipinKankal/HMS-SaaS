import test from 'node:test';
import assert from 'node:assert/strict';

import { editBranchStaff, listBranchStaff, createBranchStaff, listBranchStaffAudit } from './branchStaffDemoService.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'h1', organizationId: 'o1', branchId: 'b1', adminId: 'a1' };
const onboarding = { version: 1, hospitals: [{ id: 'h1', organizationId: 'o1', registeredBranches: [{ branchId: 'b1', admin: { id: 'a1', status: 'ACTIVE' } }, { branchId: 'b2', admin: { id: 'a2', status: 'ACTIVE' } }] }] };
function storage() { const map = new Map([['hms-super-admin-hospital-onboarding:v1', JSON.stringify(onboarding)]]); return { getItem: (k) => map.get(k) || null, setItem: (k, v) => map.set(k, v) }; }
const fields = { name: 'Test Doctor', email: 'test@example.com', role: 'DOCTOR' };
test('create and edit scoped staff draft with audit and version', () => { const s = storage(); const r = createBranchStaff(session, fields, s); assert.equal(r.status, 'DRAFT'); assert.equal(listBranchStaff(session, s).length, 1); const updated = editBranchStaff(session, r.id, { ...fields, name: 'Updated Doctor' }, 1, s); assert.equal(updated.version, 2); assert.equal(listBranchStaffAudit(session, s).length, 2); assert.throws(() => editBranchStaff(session, r.id, fields, 1, s), /Stale/); });
test('duplicate and invalid roles rejected', () => { const s = storage(); createBranchStaff(session, fields, s); assert.throws(() => createBranchStaff(session, fields, s), /already exists/); assert.throws(() => createBranchStaff(session, { ...fields, role: 'SUPER_ADMIN' }, s), /approved staff role/); });
test('revoked and cross-branch admins denied', () => { const s = storage(); createBranchStaff(session, fields, s); assert.throws(() => listBranchStaff({ ...session, branchId: 'b2' }, s), /denied/); onboarding.hospitals[0].registeredBranches[0].admin.status = 'REVOKED'; s.setItem('hms-super-admin-hospital-onboarding:v1', JSON.stringify(onboarding)); assert.throws(() => listBranchStaff(session, s), /denied/); onboarding.hospitals[0].registeredBranches[0].admin.status = 'ACTIVE'; });
