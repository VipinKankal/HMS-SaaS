const ONBOARDING_KEY = 'hms-super-admin-hospital-onboarding:v1';
function readState(storage) {
  const raw = storage.getItem(ONBOARDING_KEY);
  if (!raw) return { hospitals: [] };
  const state = JSON.parse(raw);
  if (state?.version !== 1 || !Array.isArray(state.hospitals)) throw new Error('Invalid onboarding state.');
  return state;
}

/** A demo login is bound to exactly one branch. Never infer access from other branches in the hospital. */
export function getAuthorizedAdminBranches(session, storage = localStorage) {
  if (!session || session.authenticated !== true || session.role !== 'HOSPITAL_ADMIN') return [];
  const state = readState(storage);
  const hospital = state.hospitals.find((item) => item.id === session.hospitalId && item.organizationId === session.organizationId);
  if (!hospital) return [];
  return (hospital.registeredBranches || []).filter((branch) =>
    branch.branchId === session.branchId && branch.admin?.id === session.adminId && branch.admin?.status === 'ACTIVE'
  ).map((branch) => ({ branchId: branch.branchId, name: branch.name || branch.branchName || branch.branchId }));
}

export function assertSelectedAdminBranch(session, selectedBranchId, storage = localStorage) {
  const branches = getAuthorizedAdminBranches(session, storage);
  if (!selectedBranchId || !branches.some((branch) => branch.branchId === selectedBranchId)) {
    throw new Error('Branch access denied. Sign in with an authorized branch account.');
  }
  return branches.find((branch) => branch.branchId === selectedBranchId);
}
