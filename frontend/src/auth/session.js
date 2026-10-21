const SESSION_STORAGE_KEY = 'hms.auth.session.v1';

const emptySession = Object.freeze({
  accessToken: null,
  refreshToken: null,
  auth: null,
  selectedBranch: null,
});

function loadSession() {
  try {
    const raw = window.sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) return emptySession;
    const saved = JSON.parse(raw);
    if (!saved?.accessToken || !saved?.refreshToken || !saved?.auth) return emptySession;
    return Object.freeze({
      accessToken: saved.accessToken,
      refreshToken: saved.refreshToken,
      auth: saved.auth,
      selectedBranch: saved.selectedBranch || null,
    });
  } catch {
    return emptySession;
  }
}

function persistSession(nextSession) {
  try {
    if (!nextSession.accessToken || !nextSession.refreshToken) {
      window.sessionStorage.removeItem(SESSION_STORAGE_KEY);
      return;
    }
    window.sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(nextSession));
  } catch {
    // Session storage may be disabled. The in-memory session remains usable for this page.
  }
}

let session = loadSession();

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
  persistSession(session);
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
      // The refresh response organization DTO omits the routing slug; carry the
      // verified slug forward so tenant guards keep working after a token refresh.
      organization: auth.organization
        ? { ...auth.organization, slug: auth.organization.slug || session.auth?.organization?.slug || null }
        : session.auth?.organization,
      branches: auth.branches || session.auth?.branches || [],
      roles: auth.roles || session.auth?.roles || [],
      permissions: auth.permissions || session.auth?.permissions || [],
      features: auth.features || session.auth?.features || [],
    },
  });
  persistSession(session);
  emit('refreshed');
}

export function selectSessionBranch(branch) {
  session = Object.freeze({ ...session, selectedBranch: branch });
  persistSession(session);
  emit('branch-selected');
}

export function clearSession(reason = 'logout') {
  session = emptySession;
  persistSession(session);
  emit(reason);
}

export function subscribeToSession(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}
