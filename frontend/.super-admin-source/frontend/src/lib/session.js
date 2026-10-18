let session = Object.freeze({
  accessToken: null,
  refreshToken: null,
  auth: null,
  selectedBranch: null,
});

const listeners = new Set();

function emit(event) {
  listeners.forEach((listener) => listener(session, event));
}

export function getSession() {
  return session;
}

export function getAccessToken() {
  return session.accessToken;
}

export function getRefreshToken() {
  return session.refreshToken;
}

export function setAuthenticatedSession(auth) {
  session = Object.freeze({
    accessToken: auth.accessToken,
    refreshToken: auth.refreshToken,
    auth: {
      user: auth.user,
      organization: auth.organization,
      branches: auth.branches || [],
      roles: auth.roles || [],
      permissions: auth.permissions || [],
      features: auth.features || [],
      expiresIn: auth.expiresIn,
    },
    selectedBranch: auth.selectedBranch || null,
  });
  emit('authenticated');
}

export function updateSessionTokens(auth) {
  if (!auth?.accessToken || !auth?.refreshToken) {
    throw new Error('The authentication response did not contain replacement tokens.');
  }
  session = Object.freeze({
    ...session,
    accessToken: auth.accessToken,
    refreshToken: auth.refreshToken,
    auth: {
      ...session.auth,
      expiresIn: auth.expiresIn,
      user: auth.user || session.auth?.user,
      organization: auth.organization || session.auth?.organization,
      branches: auth.branches || session.auth?.branches || [],
      roles: auth.roles || session.auth?.roles || [],
      permissions: auth.permissions || session.auth?.permissions || [],
      features: auth.features || session.auth?.features || [],
    },
  });
  emit('refreshed');
}

export function selectSessionBranch(branch) {
  session = Object.freeze({ ...session, selectedBranch: branch });
  emit('branch-selected');
}

export function clearSession(reason = 'logout') {
  session = Object.freeze({
    accessToken: null,
    refreshToken: null,
    auth: null,
    selectedBranch: null,
  });
  emit(reason);
}

export function subscribeToSession(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}
