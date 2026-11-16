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
  if (hostType === 'PLATFORM') return '/super-admin/login';
  if (hostType !== 'TENANT') return null;
  if (role === 'HOSPITAL_OWNER') return '/hospital-owner/login';
  if (role === 'HOSPITAL_ADMIN') return '/hospital-admin/login';
  return '/hospital/login';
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

function getAuth(storageKey) {
  try {
    return JSON.parse(localStorage.getItem(storageKey) || 'null');
  } catch {
    return null;
  }
}

function setAuth(storageKey, auth) {
  localStorage.setItem(storageKey, JSON.stringify(auth));
}

function clearAuth(storageKey) {
  localStorage.removeItem(storageKey);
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
  const auth = getAuth(storageKey);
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
    this.listeners = [];
  }

  getAuth() {
    return getAuth(this.storageKey);
  }

  setAuth(auth) {
    setAuth(this.storageKey, auth);
    this.notifyListeners(auth);
  }

  clearAuth() {
    clearAuth(this.storageKey);
    this.notifyListeners(null);
  }

  async logout() {
    const auth = this.getAuth();
    try {
      if (auth?.refreshToken && auth?.accessToken) {
        const response = await fetch(new URL('/api/v1/auth/logout', window.location.origin), {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${auth.accessToken}` },
          body: JSON.stringify({ refreshToken: auth.refreshToken }),
        });
        if (response.status === 401) {
          this.clearAuth();
          return;
        }
        if (!response.ok) throw new Error('Logout failed. Please retry.');
      }
      this.clearAuth();
    } catch (error) {
      throw new Error(error.message || 'Unable to contact the server. Please retry logout.');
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
    const auth = this.getAuth();
    if (!auth || !auth.refreshToken) return null;
    if (!shouldSilentRefresh(auth)) return null;

    this.refreshPromise = (async () => {
      try {
        const response = await fetch('/api/v1/auth/refresh', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: auth.refreshToken }),
        });
        if (!response.ok) {
          this.clearAuth();
          return null;
        }
        const body = await response.json().catch(() => null);
        const newAuth = body?.data;
        const rotatedRefreshToken = newAuth?.refreshToken;
        if (!newAuth?.accessToken
          || typeof rotatedRefreshToken !== 'string'
          || !/^[A-Za-z0-9_-]{43}$/.test(rotatedRefreshToken)
          || rotatedRefreshToken === auth.refreshToken) {
          this.clearAuth();
          return null;
        }
        const refreshedAuth = {
          ...newAuth,
          issuedAt: Date.now(),
          lastActivityAt: auth.lastActivityAt || Date.now(),
        };
        this.setAuth(refreshedAuth);
        return refreshedAuth;
      } finally {
        this.refreshPromise = null;
      }
    })();
    return this.refreshPromise;
  }

  async apiFetch(path, options = {}) {
    const auth = this.getAuth();
    const headers = new Headers(options.headers || {});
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

    let response = await fetch(requestUrl, { ...options, headers });

    if (response.status === 401 && path !== '/api/v1/auth/login' && path !== '/api/v1/auth/refresh') {
      const refreshed = await this.silentRefresh();
      if (refreshed) {
        headers.set('Authorization', `Bearer ${refreshed.accessToken}`);
        response = await fetch(requestUrl, { ...options, headers });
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

export {
  getAuth, setAuth, clearAuth, SESSION_KEYS, SessionManager, loginPathForRole,
  getSessionManager, setHospitalRoleAuth, getSessionRoleForPath,
};
