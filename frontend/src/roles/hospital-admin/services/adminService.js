import { staffName } from './staffName.js';
import { apiData } from './demoResponse.js';
import { registerPersistedStaffWorkflowResponse } from './staffWorkflowRecoveryHook.js';
import { readOnboardingSession } from '../../super-admin/services/onboardingDemoSession.js';
import { assertOnboardingAdminAccess } from '../../super-admin/services/adminReplacementDemoService.js';

export function requireAdmin(session, branch) {
  if (typeof sessionStorage !== 'undefined') {
    const onboarding = readOnboardingSession('HOSPITAL_ADMIN');
    if (onboarding) {
      assertOnboardingAdminAccess(onboarding);
      if (branch?.id !== onboarding.branchId || session?.user?.id !== onboarding.adminId)
        throw new Error('Hospital Admin access denied for this branch session.');
    }
  }
  if (
    !session?.roles?.includes('HOSPITAL_ADMIN') ||
    !session?.user?.organizationId ||
    !branch?.id ||
    !session.branches?.some((item) => item.id === branch.id)
  )
    throw new Error('Sign in as an assigned-branch Hospital Admin.');
}
export const staffBase = '/api/v1/staff';
export async function read(api, path, params) {
  return apiData(await api.get(path, { params }));
}
export async function write(api, method, path, payload, params) {
  const result = apiData(await api.request({ method, url: path, data: payload, params }));
  const onboarding = typeof sessionStorage === 'undefined' ? null : readOnboardingSession('HOSPITAL_ADMIN');
  if (onboarding) registerPersistedStaffWorkflowResponse(onboarding, method, path, result);
  return result;
}
export async function readAll(api, path, params = {}) {
  const result = [];
  for (let page = 0; ; page += 1) {
    const value = await read(api, path, { ...params, page, size: 100 });
    if (Array.isArray(value)) return value;
    if (!value || !Array.isArray(value.content) || !Number.isInteger(value.totalElements))
      throw new Error('Invalid list response.');
    result.push(...value.content);
    if (result.length >= value.totalElements) return result;
    if (!value.content.length) throw new Error('Incomplete list response.');
  }
}
export function assertScope(rows, session, branch) {
  if (!Array.isArray(rows)) throw new Error('Invalid scoped records.');
  for (const row of rows) {
    if (row.organizationId && row.organizationId !== session.user.organizationId)
      throw new Error('Organization access denied.');
    if (row.branchId && row.branchId !== branch.id) throw new Error('Branch access denied.');
    if (row.branchIds && !row.branchIds.includes(branch.id))
      throw new Error('Branch access denied.');
  }
  return rows;
}
export async function directory(api, session, branch, params = {}) {
  requireAdmin(session, branch);
  return assertScope(
    await readAll(api, `${staffBase}/directory`, { ...params, branchId: branch.id }),
    session,
    branch
  );
}
export async function staffExtras(api, session, branch, resource, permission) {
  if (!session.permissions?.includes(permission)) throw new Error('Permission denied.');
  const staff = await directory(api, session, branch);
  // Per-staff endpoints preserve the backend scope; batches limit concurrent requests.
  const output = [];
  for (let start = 0; start < staff.length; start += 8) {
    const batch = await Promise.all(
      staff.slice(start, start + 8).map(async (person) => {
        const value = await read(
          api,
          resource === 'documents'
            ? `${staffBase}/documents`
            : `${staffBase}/${person.id}/${resource}`,
          resource === 'documents' ? { staffId: person.id } : undefined
        );
        return (Array.isArray(value) ? value : [value]).filter(Boolean).map((row) => ({
          ...row,
          staffId: person.id,
          staffName: staffName(person),
          roleCodes: person.roleCodes,
          departmentNames: person.departmentNames,
        }));
      })
    );
    output.push(...batch.flat());
  }
  return assertScope(output, session, branch);
}
export async function loadList(api, session, branch, module, params = {}) {
  requireAdmin(session, branch);
  if (['directory', 'onboarding', 'access'].includes(module))
    return directory(api, session, branch, params);
  if (['documents', 'checklist'].includes(module))
    return staffExtras(api, session, branch, module, 'USER_VIEW');
  if (module === 'invitations')
    return assertScope(
      await readAll(api, `${staffBase}/invitations`, {
        branchId: branch.id,
        status: params.status,
      }),
      session,
      branch
    );
  if (module === 'audit')
    return assertScope(
      await readAll(api, `${staffBase}/audit`, { ...params, branchId: branch.id }),
      session,
      branch
    );
  if (module === 'shifts') {
    const value = await read(api, `${staffBase}/shifts/week-schedule`, {
      branchId: branch.id,
      weekStart: params.weekStart,
    });
    return assertScope(value?.shifts, session, branch);
  }
  if (module === 'notifications') return readAll(api, '/api/v1/notifications');
  throw new Error('Unsupported staff resource.');
}
