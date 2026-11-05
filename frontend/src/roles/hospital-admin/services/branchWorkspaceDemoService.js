import { pendingTaskReviews } from 'src/roles/super-admin/services/pendingTaskRecoveryDemoService';
// Registered-branch workspace data only. Never fall back to fixed-branch legacy fixtures.
import { assertOnboardingAdminAccess } from 'src/roles/super-admin/services/adminReplacementDemoService';

export const workspaceCategories = [
  { id: 'STAFF_INVITATION', title: 'Staff Invitations' },
  { id: 'ACCESS_REQUEST', title: 'Access Requests' },
  { id: 'SHIFT_CHANGE', title: 'Shift Changes' },
];

export function getRegisteredBranchWorkspace(session, storage = localStorage, now = Date.now()) {
  const branch = assertOnboardingAdminAccess(session, storage);
  const tasks = pendingTaskReviews(session, storage, now);
  const unresolved = tasks.filter((task) => !['INVALID', 'RESOLVED'].includes(task.status));
  return {
    branchId: branch.branchId,
    branchName: branch.name,
    adminId: session.adminId,
    subscriptionStatus: branch.subscription?.status || 'UNKNOWN',
    unresolvedCount: unresolved.length,
    overdueCount: unresolved.filter((task) => task.overdue).length,
    categories: workspaceCategories.map(({ id, title }) => ({
      id, title,
      count: unresolved.filter((task) => task.category === id).length,
    })),
  };
}
