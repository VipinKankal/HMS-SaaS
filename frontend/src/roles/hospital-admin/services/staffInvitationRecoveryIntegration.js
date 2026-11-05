import { listBranchStaff } from './branchStaffDemoService.js';
import { registerVerifiedStaffPendingTask } from '../../super-admin/services/staffPendingTaskBridge.js';

/**
 * Frontend demo bridge: registers an already persisted, pending staff invitation
 * as a recoverable task. It never treats an Admin UI click as recipient acceptance.
 * Replays are idempotent; source and branch identities are checked on each call.
 */
export function registerIssuedInvitationForRecovery(session, staffId, storage = localStorage, now = Date.now()) {
  const staff = listBranchStaff(session, storage).find((item) => item.id === staffId);
  if (!staff) throw new Error('Staff record not found in authorized branch.');
  if (staff.status !== 'INVITED' || staff.invitation?.status !== 'PENDING' || !staff.invitation.id)
    throw new Error('Only a persisted pending invitation can be registered for recovery.');
  if (!session?.organizationId || !session?.branchId || !session?.adminId)
    throw new Error('Authenticated branch Admin identity is required.');
  return registerVerifiedStaffPendingTask(session, {
    category: 'STAFF_INVITATION',
    id: staff.invitation.id,
    title: `Staff invitation: ${staff.name}`,
    organizationId: session.organizationId,
    branchId: session.branchId,
    creatorId: session.adminId,
    status: 'PENDING',
    persisted: true,
  }, storage, now);
}

/** Reconcile persisted pending demo invitations after an Admin handover.
 * Source records are re-read within the current authorized branch on every call.
 * Existing recovery tasks are idempotent; errors are surfaced, never swallowed.
 */
export function reconcileBranchStaffInvitations(session, storage = localStorage, now = Date.now()) {
  const pending = listBranchStaff(session, storage).filter(
    (staff) => staff.status === 'INVITED' && staff.invitation?.status === 'PENDING' && staff.invitation.id
  );
  let created = 0;
  for (const staff of pending) {
    const result = registerIssuedInvitationForRecovery(session, staff.id, storage, now);
    if (result.created) created += 1;
  }
  return { checked: pending.length, created, existing: pending.length - created };
}
