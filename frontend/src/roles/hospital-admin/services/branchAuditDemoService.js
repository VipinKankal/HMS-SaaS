import { assertSelectedAdminBranch } from './branchSessionSecurity.js';

function readHospitalOnboarding(storage) {
  const raw = storage.getItem('hms-super-admin-hospital-onboarding:v1');
  if (!raw) return { version: 1, hospitals: [] };
  const data = JSON.parse(raw);
  if (data?.version !== 1 || !Array.isArray(data.hospitals)) throw new Error('Invalid onboarding state.');
  return data;
}

/** Read-only demo audit. Only the currently ACTIVE admin's exact branch is visible. */
export function readBranchAudit(session, storage = localStorage) {
  const { branchId } = assertSelectedAdminBranch(session, session?.branchId, storage);
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((h) => h.id === session.hospitalId && h.organizationId === session.organizationId);
  const branch = hospital?.registeredBranches?.find((b) => b.branchId === branchId);
  if (!branch) throw new Error('Branch access denied.');
  const taskIds = new Set((branch.pendingTaskReviews || []).filter((task) => task.branchId === branchId && task.organizationId === session.organizationId).map((task) => task.id));
  const events = (hospital.audit || []).filter((event) =>
    event.organizationId === session.organizationId && event.branchId === branchId &&
    (event.type?.startsWith('PENDING_TASK_') ? taskIds.has(event.taskId) : true)
  );
  return events.map((event) => ({
    id: event.id, type: event.type, at: event.at, taskId: event.taskId || null,
    actorId: event.actorId || null, reason: event.reason ? '[Redacted — see authorized source record]' : null,
    // Never expose internal tokens, document payloads, or cross-branch metadata.
  })).sort((a, b) => String(b.at || '').localeCompare(String(a.at || '')));
}

export function checkTaskVersion(session, taskId, expectedVersion, storage = localStorage) {
  assertSelectedAdminBranch(session, session?.branchId, storage);
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((h) => h.id === session.hospitalId && h.organizationId === session.organizationId);
  const branch = hospital?.registeredBranches?.find((b) => b.branchId === session.branchId);
  const task = (branch?.pendingTaskReviews || []).find((t) => t.id === taskId && t.organizationId === session.organizationId && t.branchId === session.branchId);
  if (!task) throw new Error('Pending task unavailable.');
  if (!Number.isInteger(expectedVersion) || expectedVersion !== (task.version || 1)) throw new Error('Branch State Has Changed. Refresh before retrying.');
  return true;
}
