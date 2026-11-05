import { registerPendingTaskFromSource } from './pendingTaskRecoveryDemoService.js';

// This bridge must be invoked only after the staff workflow has persisted and
// returned an authoritative record. It never invents pending tasks from UI data.
const categories = Object.freeze({
  STAFF_INVITATION: 'STAFF_INVITATION',
  ACCESS_REQUEST: 'ACCESS_REQUEST',
  SHIFT_CHANGE: 'SHIFT_CHANGE',
});

export function registerVerifiedStaffPendingTask(session, record, storage, now) {
  if (!record || !Object.hasOwn(categories, record.category))
    throw new Error('Unsupported staff workflow.');
  if (!record.persisted || !record.id || !record.creatorId)
    throw new Error('Persisted staff workflow identity and creator are required.');
  if (!['PENDING', 'AWAITING_REVIEW'].includes(record.status))
    throw new Error('Only unresolved staff workflow records can be recovered.');
  if (record.organizationId !== session?.organizationId || record.branchId !== session?.branchId)
    throw new Error('Staff workflow branch scope mismatch.');
  return registerPendingTaskFromSource(session, {
    category: categories[record.category],
    sourceId: String(record.id),
    title: String(record.title || `${record.category.replaceAll('_', ' ')} ${record.id}`),
    organizationId: record.organizationId,
    branchId: record.branchId,
    originalCreatorId: String(record.creatorId),
    status: record.status,
    verified: true,
  }, storage, now);
}
