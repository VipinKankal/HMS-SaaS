export const onboardingOwnerSessionKey = 'hms-onboarding-owner-session:v1';
export const onboardingAdminSessionKey = 'hms-onboarding-admin-session:v1';
export const ONBOARDING_SESSION_EVENT = 'hms-onboarding-session-change';

function keyFor(role) {
  if (role === 'HOSPITAL_OWNER') return onboardingOwnerSessionKey;
  if (role === 'HOSPITAL_ADMIN') return onboardingAdminSessionKey;
  throw new Error('Unsupported onboarding demo role.');
}

export function readOnboardingSession(role, storage = sessionStorage) {
  try {
    const context = JSON.parse(storage.getItem(keyFor(role)) || 'null');
    if (!context || context.role !== role || context.authenticated !== true || !context.hospitalId || !context.organizationId)
      return null;
    if (role === 'HOSPITAL_OWNER' && !context.ownerId) return null;
    if (role === 'HOSPITAL_ADMIN' && (!context.adminId || !context.branchId)) return null;
    return context;
  } catch {
    return null;
  }
}

export function writeOnboardingSession(role, context, storage = sessionStorage) {
  const next = { ...context, role, authenticated: true };
  storage.setItem(keyFor(role), JSON.stringify(next));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(ONBOARDING_SESSION_EVENT));
  return next;
}
