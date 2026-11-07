const API_URL = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '');

const SESSION_KEYS = {
  SUPER_ADMIN: 'hms-super-admin-auth',
  HOSPITAL_OWNER: 'hms-hospital-owner-auth',
  HOSPITAL_ADMIN: 'hms-hospital-admin-auth',
};

const IDLE_WARNING_MINUTES = 2;
const SILENT_REFRESH_MINUTES = 2;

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
        const response = await fetch(`${API_URL}/api/v1/auth/refresh`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: auth.refreshToken }),
        });
        if (!response.ok) {
          this.clearAuth();
          return null;
        }
        const body = await response.json();
        const newAuth = body.data;
        if (!newAuth || !newAuth.accessToken) {
          this.clearAuth();
          return null;
        }
        newAuth.refreshToken = auth.refreshToken;
        newAuth.issuedAt = Date.now();
        newAuth.lastActivityAt = auth.lastActivityAt || Date.now();
        this.setAuth(newAuth);
        return newAuth;
      } finally {
        this.refreshPromise = null;
      }
    })();
    return this.refreshPromise;
  }

  async apiFetch(path, options = {}) {
    const auth = this.getAuth();
    const headers = new Headers(options.headers || {});
    const requestUrl = new URL(`${API_URL}${path.startsWith('/') ? path : `/${path}`}`, window.location.origin);
    const isApiRequest = requestUrl.origin === window.location.origin || (API_URL && requestUrl.origin === API_URL);

    if (isApiRequest && auth?.accessToken) {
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
        if (window.location.pathname.startsWith('/super-admin')) {
          window.location.assign('/super-admin/login');
        } else if (window.location.pathname.startsWith('/hospital-admin')) {
          window.location.assign('/hospital-admin/login');
        } else if (window.location.pathname.startsWith('/hospital-owner')) {
          window.location.assign('/hospital-owner/login');
        } else if (window.location.pathname.startsWith('/hospital')) {
          window.location.assign('/hospital/login');
        }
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
  if (!sessionManagers[role]) {
    const storageKey = SESSION_KEYS[role] || SESSION_KEYS.SUPER_ADMIN;
    sessionManagers[role] = new SessionManager(storageKey, role);
  }
  return sessionManagers[role];
}

export { SessionManager, getSessionManager, SESSION_KEYS, getAuth, setAuth, clearAuth };
