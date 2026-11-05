import { demoUuid } from '../../../utils/demo-uuid.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';

const eventName = 'hms-super-admin-hospital-onboarding-change';
const id = () => `TASK-AUDIT-${demoUuid()}`;
const text = (value) => typeof value === 'string' ? value.trim() : '';
export const isPendingTaskOverdue = (task, now = Date.now()) => Boolean(task.status === 'UNDER_REVIEW' && task.followUpAt && Number.isFinite(Date.parse(task.followUpAt)) && Date.parse(task.followUpAt) < now);

function persist(state, storage, before) {
  if (storage.getItem(hospitalOnboardingStorageKey()) !== before) throw new Error('Branch State Has Changed. Refresh State before retrying.');
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify(state));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(eventName));
}
function scope(session, storage) {
  if (!session?.authenticated || session.role !== 'HOSPITAL_ADMIN') throw new Error('Hospital Admin access is required.');
  const state = readHospitalOnboarding(storage); const hospital = state.hospitals.find((item) => item.id === session.hospitalId && item.organizationId === session.organizationId);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === session.branchId);
  if (!branch || branch.admin?.id !== session.adminId || branch.admin.status !== 'ACTIVE') throw new Error('Branch access denied.');
  return { state, hospital, branch };
}
export function pendingTaskReviews(session, storage = localStorage, now = Date.now()) {
  const { branch, hospital } = scope(session, storage);
  return (branch.pendingTaskReviews || []).filter((task) => task.organizationId === hospital.organizationId && task.branchId === branch.branchId).map((task) => ({ ...task, overdue: isPendingTaskOverdue(task, now) }));
}
export function reviewPendingTask(session, taskId, action, values, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey()); const { state, hospital, branch } = scope(session, storage);
  const task = branch.pendingTaskReviews?.find((item) => item.id === taskId);
  if (!task || task.organizationId !== hospital.organizationId || task.branchId !== branch.branchId || ['INVALID', 'RESOLVED'].includes(task.status)) throw new Error('This pending task is unavailable.');
  const currentVersion = task.version || 1;
  if (values.expectedVersion !== currentVersion) {
    const error = new Error('Branch State Has Changed');
    error.conflict = { expectedVersion: values.expectedVersion, currentVersion, branchId: branch.branchId, attemptedAction: action };
    throw error;
  }
  const reason = text(values.reason); if (!values.confirmed || !reason) throw new Error('Confirmation and a reason are required.');
  if (!['STAFF_INVITATION', 'ACCESS_REQUEST', 'SHIFT_CHANGE'].includes(task.category)) throw new Error('Unsupported pending task category.');
  const replacementId = text(values.replacementTaskId);
  if (action === 'INVALID' && replacementId) {
    const replacement = branch.pendingTaskReviews?.find((candidate) => candidate.id === replacementId);
    if (!replacement || replacement.id === task.id || replacement.organizationId !== hospital.organizationId || replacement.branchId !== branch.branchId || replacement.category !== task.category || ['INVALID', 'RESOLVED'].includes(replacement.status)) throw new Error('Replacement task must be an existing, active task of the same category and branch.');
  }
  if (action === 'REVIEW' && values.followUpAt && !Number.isFinite(Date.parse(values.followUpAt))) throw new Error('Enter a valid follow-up date.');
  if (action === 'ACCEPT') { task.currentResponsibleAdminId = session.adminId; task.status = 'RESPONSIBILITY_ACCEPTED'; }
  else if (action === 'INVALID') { task.status = 'INVALID'; task.invalidReason = reason; task.replacementTaskId = replacementId || null; }
  else if (action === 'REVIEW') { task.status = 'UNDER_REVIEW'; task.followUpAt = values.followUpAt || null; }
  else throw new Error('Unsupported pending task action.');
  const audit = { id: id(), type: `PENDING_TASK_${action}`, actorId: session.adminId, at: new Date(now).toISOString(), reason, taskId: task.id, organizationId: hospital.organizationId, branchId: branch.branchId };
  task.history = [...(task.history || []), audit]; hospital.audit = [...(hospital.audit || []), audit];
  task.version = currentVersion + 1;
  persist(state, storage, before); return task;
}

// Explicit adapter for VERIFIED, branch-scoped source records. Call only from an
// authorized staff-management workflow; never synthesize records from demo fixtures.
export function registerPendingTaskFromSource(session, source, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = scope(session, storage);
  const category = text(source?.category);
  const sourceId = text(source?.sourceId);
  const title = text(source?.title);
  if (!['STAFF_INVITATION', 'ACCESS_REQUEST', 'SHIFT_CHANGE'].includes(category) || !sourceId || !title)
    throw new Error('A valid staff-management source record is required.');
  if (source.organizationId !== hospital.organizationId || source.branchId !== branch.branchId)
    throw new Error('Source record belongs to another branch.');
  if (!source.verified || !['PENDING', 'AWAITING_REVIEW'].includes(source.status))
    throw new Error('Source record must be verified and pending.');
  if (!text(source.originalCreatorId)) throw new Error('Original task creator is required.');
  const taskId = `SOURCE:${category}:${sourceId}`;
  const existing = (branch.pendingTaskReviews || []).find((task) => task.id === taskId);
  if (existing) {
    // A source identifier is immutable. Do not silently treat a conflicting
    // payload as an idempotent replay (including after the source is closed).
    if (existing.sourceId !== sourceId || existing.category !== category ||
        existing.organizationId !== hospital.organizationId || existing.branchId !== branch.branchId ||
        existing.originalCreatorId !== source.originalCreatorId || existing.title !== title)
      throw new Error('Source task identity conflict. Refresh and investigate before retrying.');
    return { ...existing, created: false };
  }
  const task = { id: taskId, sourceId, category, title, status: 'PENDING',
    organizationId: hospital.organizationId, branchId: branch.branchId,
    originalCreatorId: source.originalCreatorId, currentResponsibleAdminId: null,
    createdAt: new Date(now).toISOString(), version: 1, history: [] };
  branch.pendingTaskReviews = [...(branch.pendingTaskReviews || []), task];
  const audit = { id: id(), type: 'PENDING_TASK_REGISTERED', taskId,
    actorId: session.adminId, organizationId: hospital.organizationId,
    branchId: branch.branchId, at: new Date(now).toISOString(), sourceId };
  task.history.push(audit); hospital.audit = [...(hospital.audit || []), audit];
  persist(state, storage, before);
  return { ...task, created: true };
}
