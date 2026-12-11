import { resolveHostname } from './hostnameResolver.js';

const SESSION_KEYS = {
  SUPER_ADMIN: 'hms-super-admin-auth',
  HOSPITAL: 'hms-hospital-auth',
  HOSPITAL_OWNER: 'hms-hospital-owner-auth',
  HOSPITAL_ADMIN: 'hms-hospital-admin-auth',
  DOCTOR: 'hms-doctor-auth',
  LABORATORY: 'hms-laboratory-auth',
  RADIOLOGY: 'hms-radiology-auth',
  RECEPTIONIST: 'hms-receptionist-auth',
};

const IDLE_WARNING_MINUTES = 2;
const SILENT_REFRESH_MINUTES = 2;

function csrfHeaders(headers) {
  const token = document.cookie.match(/(?:^|; )hms-csrf-token=([^;]*)/)?.[1];
  if (token) headers.set('X-CSRF-Token', decodeURIComponent(token));
  return headers;
}

function under(pathname, prefix) {
  return pathname === prefix || pathname.startsWith(`${prefix}/`);
}

function getSessionRoleForPath(hostType, pathname) {
  if (hostType === 'PLATFORM') return 'SUPER_ADMIN';
  if (under(pathname, '/hospital-owner') || under(pathname, '/owner/setup-password')) return 'HOSPITAL_OWNER';
  if (under(pathname, '/hospital-admin') || under(pathname, '/admin/setup-password')) return 'HOSPITAL_ADMIN';
  if (under(pathname, '/doctor')) return 'DOCTOR';
  if (under(pathname, '/laboratory')) return 'LABORATORY';
  if (under(pathname, '/radiology')) return 'RADIOLOGY';
  if (under(pathname, '/receptionist')) return 'RECEPTIONIST';
  return 'HOSPITAL';
}

function loginPathForRole(role, hostType) {
  if (role !== 'SUPER_ADMIN' && role !== 'HOSPITAL') return '/login';
  if (role === 'HOSPITAL') return '/login';
  if (hostType === 'PLATFORM') return '/super-admin/login';
  if (hostType !== 'TENANT') return null;
  return '/login';
}

function setHospitalRoleAuth(role, auth) {
  const sessionRole = {
    HOSPITAL_OWNER: 'HOSPITAL_OWNER',
    HOSPITAL_ADMIN: 'HOSPITAL_ADMIN',
    DOCTOR: 'DOCTOR',
    RECEPTIONIST: 'RECEPTIONIST',
    LABORATORY_STAFF: 'LABORATORY',
    RADIOLOGY_STAFF: 'RADIOLOGY',
  }[role];
  if (!sessionRole) return false;
  getSessionManager(sessionRole).setAuth({ ...auth, selectedRole: role });
  return true;
}

function getStoredAuth(storageKey) {
  try {
    return JSON.parse(localStorage.getItem(storageKey) || 'null');
  } catch {
    return null;
  }
}

function getAccessTokenStorageKey(storageKey) {
  return `${storageKey}:access-token`;
}

function normalizeAuth(auth) {
  if (!auth?.accessToken) return auth;
  return {
    ...auth,
    issuedAt: auth.issuedAt || Date.now(),
    accessTokenLifetimeSeconds: auth.accessTokenLifetimeSeconds || auth.expiresIn,
  };
}

function setAuth(storageKey, auth) {
  const normalized = normalizeAuth(auth);
  const { accessToken, ...metadata } = normalized || {};
  localStorage.setItem(storageKey, JSON.stringify(metadata));
  const accessTokenKey = getAccessTokenStorageKey(storageKey);
  if (accessToken) globalThis.sessionStorage?.setItem(accessTokenKey, accessToken);
  else globalThis.sessionStorage?.removeItem(accessTokenKey);
  const role = Object.keys(SESSION_KEYS).find((key) => SESSION_KEYS[key] === storageKey);
  if (role && sessionManagers[role]) sessionManagers[role].auth = normalized ? { ...normalized } : null;
  return normalized;
}

function clearAuth(storageKey) {
  localStorage.removeItem(storageKey);
  globalThis.sessionStorage?.removeItem(getAccessTokenStorageKey(storageKey));
}

function getTokenExpiry(auth) {
  if (!auth?.accessTokenLifetimeSeconds || !auth?.issuedAt) return null;
  return auth.issuedAt + auth.accessTokenLifetimeSeconds * 1000;
}

function shouldSilentRefresh(auth) {
  const expiry = getTokenExpiry(auth);
  if (!expiry) return false;
  const now = Date.now();
  const refreshThreshold = SILENT_REFRESH_MINUTES * 60 * 1000;
  return now + refreshThreshold >= expiry;
}

function isIdleExpired(auth, idleTimeoutMinutes) {
  if (!auth?.lastActivityAt) return false;
  const now = Date.now();
  const idleThreshold = idleTimeoutMinutes * 60 * 1000;
  return now - auth.lastActivityAt >= idleThreshold;
}

function shouldWarnIdle(auth, idleTimeoutMinutes) {
  if (!auth?.lastActivityAt) return false;
  const now = Date.now();
  const idleThreshold = idleTimeoutMinutes * 60 * 1000;
  const warningThreshold = IDLE_WARNING_MINUTES * 60 * 1000;
  return now - auth.lastActivityAt >= idleThreshold - warningThreshold;
}

function updateLastActivity(storageKey) {
  const role = Object.keys(SESSION_KEYS).find((key) => SESSION_KEYS[key] === storageKey);
  const auth = role && sessionManagers[role] ? sessionManagers[role].auth : getStoredAuth(storageKey);
  if (auth) {
    auth.lastActivityAt = Date.now();
    setAuth(storageKey, auth);
  }
}

class SessionManager {
  constructor(storageKey, role) {
    this.storageKey = storageKey;
    this.role = role;
    this.refreshPromise = null;
    this.bootstrapPromise = null;
    this.auth = null;
    this.listeners = [];
    this.logoutChannel = null;
    if (typeof BroadcastChannel !== 'undefined') {
      this.logoutChannel = new BroadcastChannel('hms-auth-logout');
      this.logoutChannel.addEventListener('message', (event) => {
        if (event.data?.type !== 'LOGGED_OUT') return;
        this.clearAuth();
        const hostType = resolveHostname(window.location.host).type;
        const loginPath = loginPathForRole(this.role, hostType);
        if (loginPath && window.location.pathname !== loginPath) {
          window.location.assign(loginPath);
        }
      });
    }
  }

  getAuth() {
    return this.auth;
  }

  setAuth(auth) {
    this.auth = setAuth(this.storageKey, auth);
    this.notifyListeners(this.auth);
  }

  clearAuth() {
    clearAuth(this.storageKey);
    this.auth = null;
    this.notifyListeners(null);
  }

  async bootstrap() {
    if (this.auth?.accessToken) return this.auth;
    if (this.bootstrapPromise) return this.bootstrapPromise;
    const stored = getStoredAuth(this.storageKey);
    const storedAccessToken = globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(this.storageKey))
      || stored?.accessToken;
    if (storedAccessToken) {
      const restored = normalizeAuth({ ...stored, accessToken: storedAccessToken });
      if (getTokenExpiry(restored) > Date.now()) {
        this.setAuth(restored);
        return this.auth;
      }
      globalThis.sessionStorage?.removeItem(getAccessTokenStorageKey(this.storageKey));
    }
    this.bootstrapPromise = (async () => {
      try {
        const response = await fetch('/api/v1/auth/refresh', {
          method: 'POST', headers: csrfHeaders(new Headers({ 'Content-Type': 'application/json' })), credentials: 'include',
        });
        if (!response.ok) return this.auth?.accessToken ? this.auth : null;
        const body = await response.json().catch(() => null);
        const auth = body?.data;
        if (!auth?.accessToken) return null;
        const hydrated = normalizeAuth({
          ...stored,
          ...auth,
          issuedAt: Date.now(),
          lastActivityAt: stored?.lastActivityAt || Date.now(),
        });
        this.setAuth(hydrated);
        return hydrated;
      } finally {
        this.bootstrapPromise = null;
      }
    })();
    return this.bootstrapPromise;
  }

  async logout() {
    const auth = this.getAuth();
    try {
      const headers = csrfHeaders(new Headers({ 'Content-Type': 'application/json' }));
      if (auth?.accessToken) headers.set('Authorization', `Bearer ${auth.accessToken}`);
      const response = await fetch(new URL('/api/v1/auth/logout', window.location.origin), {
        method: 'POST',
        headers,
        credentials: 'include',
      });
      if (!response.ok) {
        this.clearAuth();
        this.broadcastLogout();
        throw new Error(response.status === 401 || response.status === 403
          ? 'Logout could not be confirmed by the server.'
          : 'Logout failed. Please retry.');
      }
      this.clearAuth();
      this.broadcastLogout();
    } catch (error) {
      this.clearAuth();
      this.broadcastLogout();
      throw new Error(error.message || 'Unable to contact the server. Please retry logout.');
    }
  }

  broadcastLogout() {
    if (this.logoutChannel) {
      this.logoutChannel.postMessage({ type: 'LOGGED_OUT' });
    }
  }

  onAuthChange(listener) {
    this.listeners.push(listener);
    return () => {
      this.listeners = this.listeners.filter((l) => l !== listener);
    };
  }

  notifyListeners(auth) {
    this.listeners.forEach((listener) => listener(auth));
  }

  recordActivity() {
    updateLastActivity(this.storageKey);
  }

  async silentRefresh() {
    if (this.refreshPromise) return this.refreshPromise;
    const auth = this.getAuth() || await this.bootstrap();
    if (!auth) return null;
    if (!shouldSilentRefresh(auth)) return null;

    this.refreshPromise = (async () => {
      try {
        const response = await fetch('/api/v1/auth/refresh', {
          method: 'POST',
          headers: csrfHeaders(new Headers({ 'Content-Type': 'application/json' })),
          credentials: 'include',
        });
        if (!response.ok) {
          this.clearAuth();
          return null;
        }
        const body = await response.json().catch(() => null);
        const newAuth = body?.data;
        if (!newAuth?.accessToken) {
          this.clearAuth();
          return null;
        }
        const refreshedAuth = {
          ...newAuth,
          issuedAt: Date.now(),
          lastActivityAt: auth.lastActivityAt || Date.now(),
        };
        this.setAuth(refreshedAuth);
        return this.auth;
      } finally {
        this.refreshPromise = null;
      }
    })();
    return this.refreshPromise;
  }

  async apiFetch(path, options = {}) {
    const auth = this.getAuth();
    const headers = new Headers(options.headers || {});
    csrfHeaders(headers);
    if (/^(?:[a-z][a-z\d+.-]*:|\/\/)/i.test(path)) {
      throw new Error('API requests must use the current HMS origin.');
    }
    const requestUrl = new URL(path.startsWith('/') ? path : `/${path}`, window.location.origin);
    if (requestUrl.origin !== window.location.origin) {
      throw new Error('API requests must use the current HMS origin.');
    }

    if (auth?.accessToken) {
      headers.set('Authorization', `Bearer ${auth.accessToken}`);
    }

    this.recordActivity();

    let response = await fetch(requestUrl, { ...options, headers, credentials: 'include' });

    if (response.status === 401 && path !== '/api/v1/auth/login' && path !== '/api/v1/auth/refresh') {
      const refreshed = await this.silentRefresh();
      if (refreshed) {
        headers.set('Authorization', `Bearer ${refreshed.accessToken}`);
        response = await fetch(requestUrl, { ...options, headers, credentials: 'include' });
      } else {
        this.clearAuth();
        const hostType = resolveHostname(window.location.host).type;
        const loginPath = loginPathForRole(this.role, hostType);
        if (loginPath) window.location.assign(loginPath);
      }
    }

    return response;
  }

  getIdleStatus(idleTimeoutMinutes) {
    const auth = this.getAuth();
    if (!auth) return { idle: false, warning: false, expired: false };
    return {
      expired: isIdleExpired(auth, idleTimeoutMinutes),
      warning: shouldWarnIdle(auth, idleTimeoutMinutes),
      idle: false,
    };
  }
}

const sessionManagers = {};

function getSessionManager(role) {
  if (!SESSION_KEYS[role]) throw new Error(`Unsupported session role: ${role}`);
  if (!sessionManagers[role]) {
    const storageKey = SESSION_KEYS[role];
    sessionManagers[role] = new SessionManager(storageKey, role);
  }
  return sessionManagers[role];
}

function hasSessionPermission(role, permission) {
  return getSessionManager(role).getAuth()?.permissions?.includes(permission) === true;
}

export {
  setAuth, clearAuth, SESSION_KEYS, SessionManager, loginPathForRole, getSessionManager,
  setHospitalRoleAuth, hasSessionPermission, getSessionRoleForPath, getStoredAuth as getAuth,
};
