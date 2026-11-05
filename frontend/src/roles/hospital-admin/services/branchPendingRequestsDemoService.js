import { demoUuid } from '../../../utils/demo-uuid.js';
import { assertSelectedAdminBranch } from './branchSessionSecurity.js';
import { registerVerifiedStaffPendingTask } from '../../super-admin/services/staffPendingTaskBridge.js';

const KEY = 'hms-branch-pending-requests:v1';
const CATEGORIES = ['ACCESS_REQUEST', 'SHIFT_CHANGE'];
const scoped = (s, db) => { assertSelectedAdminBranch(s, s?.branchId, db); return `${s.organizationId}:${s.hospitalId}:${s.branchId}`; };
function read(db) { const data = JSON.parse(db.getItem(KEY) || '{"records":[],"audit":[]}'); if (!Array.isArray(data.records) || !Array.isArray(data.audit)) throw new Error('Invalid pending request state.'); return data; }
export function listBranchPendingRequests(session, db = localStorage) {
  const key = scoped(session, db);
  return read(db).records.filter(r => r.scope === key).map(({scope: unused, ...r}) => r);
}
export function createBranchPendingRequest(session, input, db = localStorage, now = Date.now()) {
  const key = scoped(session, db);
  if (!CATEGORIES.includes(input?.category)) throw new Error('Unsupported request category.');
  const title = String(input.title || '').trim();
  if (title.length < 5 || title.length > 160) throw new Error('Request description must be 5–160 characters.');
  const data = read(db);
  const record = {id: demoUuid(), category: input.category, title, status: 'PENDING', version: 1, creatorId: session.adminId, organizationId: session.organizationId, branchId: session.branchId, scope: key, createdAt: new Date(now).toISOString()};
  data.records.push(record);
  data.audit.push({id: demoUuid(), scope: key, requestId: record.id, action: 'PENDING_REQUEST_CREATED', adminId: session.adminId, at: record.createdAt});
  scoped(session, db);
  db.setItem(KEY, JSON.stringify(data));
  return { ...record, scope: undefined };
}
export function syncBranchPendingRequests(session, db = localStorage, now = Date.now()) {
  const pending = listBranchPendingRequests(session, db).filter(r => r.status === 'PENDING');
  let created = 0;
  for (const record of pending) {
    const result = registerVerifiedStaffPendingTask(session, {...record, persisted: true}, db, now);
    if (result.created) created += 1;
  }
  return {checked: pending.length, created, existing: pending.length - created};
}
