import { demoUuid } from '../../../utils/demo-uuid.js';
import { assertSelectedAdminBranch } from './branchSessionSecurity.js';

const KEY = 'hms-hospital-admin-branch-staff:v1';
const ROLES = ['DOCTOR', 'RECEPTIONIST', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF'];
function scope(session, storage) {
  assertSelectedAdminBranch(session, session?.branchId, storage);
  return `${session.organizationId}:${session.hospitalId}:${session.branchId}`;
}
function load(storage) {
  const raw = storage.getItem(KEY);
  if (!raw) return { version: 1, records: [], audit: [] };
  const value = JSON.parse(raw);
  if (value.version !== 1 || !Array.isArray(value.records) || !Array.isArray(value.audit)) throw new Error('Invalid staff demo state.');
  return value;
}
function save(storage, state) { storage.setItem(KEY, JSON.stringify(state)); }
function validate(fields) {
  const name = String(fields.name || '').trim();
  const email = String(fields.email || '').trim().toLowerCase();
  if (name.length < 2 || name.length > 120) throw new Error('Staff name must be 2–120 characters.');
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) throw new Error('Enter a valid email.');
  if (!ROLES.includes(fields.role)) throw new Error('Select an approved staff role.');
  return { name, email, role: fields.role };
}
export function listBranchStaff(session, storage = localStorage) {
  const branchScope = scope(session, storage);
  return load(storage).records.filter((r) => r.scope === branchScope).map(({ scope: ignored, ...record }) => record);
}
export function listBranchStaffAudit(session, storage = localStorage) {
  const branchScope = scope(session, storage);
  return load(storage).audit.filter((r) => r.scope === branchScope).map(({ scope: ignored, ...event }) => event);
}
export function createBranchStaff(session, fields, storage = localStorage) {
  const branchScope = scope(session, storage);
  const data = validate(fields);
  const state = load(storage);
  if (state.records.some((r) => r.scope === branchScope && r.email === data.email && r.status !== 'INACTIVE')) throw new Error('Staff email already exists in this branch.');
  const record = { ...data, id: demoUuid(), status: 'DRAFT', version: 1, scope: branchScope, createdAt: new Date().toISOString() };
  state.records.push(record);
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: record.id, action: 'STAFF_DRAFT_CREATED', adminId: session.adminId, at: new Date().toISOString() });
  scope(session, storage);
  save(storage, state);
  return { ...record, scope: undefined };
}
export function editBranchStaff(session, id, fields, expectedVersion, storage = localStorage) {
  const branchScope = scope(session, storage);
  const state = load(storage);
  const record = state.records.find((r) => r.id === id && r.scope === branchScope);
  if (!record) throw new Error('Staff record not found in authorized branch.');
  if (record.version !== expectedVersion) throw new Error('Stale staff record. Refresh and retry manually.');
  if (record.status !== 'DRAFT') throw new Error('Only draft staff records can be edited.');
  const data = validate(fields);
  if (state.records.some((r) => r !== record && r.scope === branchScope && r.email === data.email && r.status !== 'INACTIVE')) throw new Error('Staff email already exists in this branch.');
  Object.assign(record, data, { version: record.version + 1 });
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: id, action: 'STAFF_DRAFT_EDITED', adminId: session.adminId, at: new Date().toISOString() });
  scope(session, storage);
  save(storage, state);
  return { ...record, scope: undefined };
}

/** Demo-only staff onboarding handoff. This does not issue invitations or create accounts. */
export function submitBranchStaffForReview(session, id, expectedVersion, storage = localStorage) {
  const branchScope = scope(session, storage);
  const state = load(storage);
  const record = state.records.find((r) => r.id === id && r.scope === branchScope);
  if (!record) throw new Error('Staff record not found in authorized branch.');
  if (record.version !== expectedVersion) throw new Error('Stale staff record. Refresh and retry manually.');
  if (record.status !== 'DRAFT') throw new Error('Only draft staff records can be submitted.');
  record.status = 'PENDING_REVIEW';
  record.version += 1;
  record.submittedAt = new Date().toISOString();
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: id, action: 'STAFF_DRAFT_SUBMITTED_FOR_REVIEW', adminId: session.adminId, at: record.submittedAt });
  scope(session, storage);
  save(storage, state);
  return { ...record, scope: undefined };
}

export function returnBranchStaffToDraft(session, id, expectedVersion, reason, storage = localStorage) {
  const branchScope = scope(session, storage);
  const explanation = String(reason || '').trim();
  if (explanation.length < 5) throw new Error('A return reason of at least 5 characters is required.');
  const state = load(storage);
  const record = state.records.find((r) => r.id === id && r.scope === branchScope);
  if (!record) throw new Error('Staff record not found in authorized branch.');
  if (record.version !== expectedVersion) throw new Error('Stale staff record. Refresh and retry manually.');
  if (record.status !== 'PENDING_REVIEW') throw new Error('Only pending review records can be returned.');
  record.status = 'DRAFT';
  record.version += 1;
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: id, action: 'STAFF_REVIEW_RETURNED_TO_DRAFT', reason: explanation, adminId: session.adminId, at: new Date().toISOString() });
  scope(session, storage);
  save(storage, state);
  return { ...record, scope: undefined };
}

/** Frontend-only invitation lifecycle. Codes and activation are simulated; no real authentication is provisioned. */
export function approveBranchStaffReview(session, id, expectedVersion, storage = localStorage) {
  const branchScope = scope(session, storage);
  const state = load(storage);
  const record = state.records.find((r) => r.id === id && r.scope === branchScope);
  if (!record) throw new Error('Staff record not found in authorized branch.');
  if (record.version !== expectedVersion) throw new Error('Stale staff record. Refresh and retry manually.');
  if (record.status !== 'PENDING_REVIEW') throw new Error('Only pending review staff can be approved.');
  record.status = 'APPROVED'; record.version += 1;
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: id, action: 'STAFF_REVIEW_APPROVED', adminId: session.adminId, at: new Date().toISOString() });
  scope(session, storage); save(storage, state);
  return { ...record, scope: undefined };
}

export function issueBranchStaffDemoInvitation(session, id, expectedVersion, storage = localStorage) {
  const branchScope = scope(session, storage);
  const state = load(storage);
  const record = state.records.find((r) => r.id === id && r.scope === branchScope);
  if (!record) throw new Error('Staff record not found in authorized branch.');
  if (record.version !== expectedVersion) throw new Error('Stale staff record. Refresh and retry manually.');
  if (record.status !== 'APPROVED') throw new Error('Only approved staff can be invited.');
  record.status = 'INVITED'; record.version += 1;
  record.invitation = { id: demoUuid(), issuedAt: new Date().toISOString(), status: 'PENDING' };
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: id, action: 'STAFF_DEMO_INVITATION_ISSUED', adminId: session.adminId, at: record.invitation.issuedAt });
  scope(session, storage); save(storage, state);
  return { ...record, scope: undefined };
}

/** Simulates recipient acceptance; requires exact invitation ID and intended email. Does not create a real login. */
export function acceptBranchStaffDemoInvitation(session, id, invitationId, email, expectedVersion, storage = localStorage) {
  const branchScope = scope(session, storage);
  const state = load(storage);
  const record = state.records.find((r) => r.id === id && r.scope === branchScope);
  if (!record) throw new Error('Staff record not found in authorized branch.');
  if (record.version !== expectedVersion) throw new Error('Stale staff record. Refresh and retry manually.');
  if (record.status !== 'INVITED' || record.invitation?.status !== 'PENDING') throw new Error('No pending invitation for this staff record.');
  if (record.invitation.id !== invitationId || record.email !== String(email || '').trim().toLowerCase()) throw new Error('Invitation identity mismatch.');
  record.status = 'ACCEPTED_DEMO'; record.version += 1;
  record.invitation.status = 'ACCEPTED'; record.invitation.acceptedAt = new Date().toISOString();
  state.audit.push({ id: demoUuid(), scope: branchScope, staffId: id, action: 'STAFF_DEMO_INVITATION_ACCEPTED', adminId: session.adminId, at: record.invitation.acceptedAt });
  scope(session, storage); save(storage, state);
  return { ...record, scope: undefined };
}
