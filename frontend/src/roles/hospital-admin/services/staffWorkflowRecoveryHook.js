import { registerVerifiedStaffPendingTask } from '../../super-admin/services/staffPendingTaskBridge.js';

// Opt-in contract for a successful, persisted staff workflow response.
// Never infer a task from a request body, a demo fixture, or an HTTP 2xx alone.
const supportedPaths = [
  /^\/api\/v1\/staff\/onboarding$/,
  /^\/api\/v1\/staff\/invitations(?:\/[^/]+)?$/,
  /^\/api\/v1\/staff\/[^/]+\/access(?:\/status)?$/,
  /^\/api\/v1\/staff\/shifts\/assignments(?:\/[^/]+)?$/,
];

export function registerPersistedStaffWorkflowResponse(session, method, path, response, storage, now) {
  if (!['post', 'patch', 'put'].includes(String(method).toLowerCase())) return null;
  if (!supportedPaths.some((pattern) => pattern.test(path))) return null;
  // Only an authoritative response carrying the explicit recovery contract is eligible.
  // Legacy demo responses without this contract remain untouched.
  const record = response?.pendingTaskRecovery;
  if (!record) return null;
  if (!session?.authenticated || session.role !== 'HOSPITAL_ADMIN')
    throw new Error('Authenticated Hospital Admin session required for recovery registration.');
  return registerVerifiedStaffPendingTask(session, record, storage, now);
}
