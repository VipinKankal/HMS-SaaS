const OWNER_AUTH_STORAGE_KEY = 'hms-hospital-owner-auth';

function readOwnerAuth() {
  try {
    return JSON.parse(localStorage.getItem(OWNER_AUTH_STORAGE_KEY) || 'null');
  } catch {
    return null;
  }
}

function clearOwnerAuth() {
  localStorage.removeItem(OWNER_AUTH_STORAGE_KEY);
}

function ownerIdentity(auth = readOwnerAuth()) {
  if (!auth?.accessToken || !auth.roles?.includes('HOSPITAL_OWNER') || !auth.organization?.id) return null;
  return { role: 'HOSPITAL_OWNER', organizationId: auth.organization.id };
}

export { readOwnerAuth, ownerIdentity, clearOwnerAuth, OWNER_AUTH_STORAGE_KEY };
