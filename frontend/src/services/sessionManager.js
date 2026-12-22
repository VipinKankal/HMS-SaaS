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
const HOSPITAL_SESSION_ROLES = Object.keys(SESSION_KEYS).filter((role) => role !== 'SUPER_ADMIN');
const TAB_ID = `${Date.now()}-${Math.random()}`;
let hospitalReplacementChannel = null;
const hospitalLogoutRequests = new Map();
let hospitalLogoutRecoveryPromise = null;
let hospitalLogoutRetryTimer = null;
const hospitalLogoutRecoveryWindows = new WeakSet();
const HOSPITAL_REPLACEMENT_STORAGE_KEY = 'hms-hospital-session-replacement';
const HOSPITAL_PENDING_LOGOUT_PREFIX = 'hms-hospital-pending-logout:';
const HOSPITAL_LOGOUT_LOCK_PREFIX = 'hms-hospital-logout-lock:';
const HOSPITAL_COMPLETED_LOGOUTS_KEY = 'hms-hospital-completed-logouts';
const COMPLETED_LOGOUT_TTL_MS = 2 * 60 * 1000;
const MAX_OLD_SESSIONS_PER_REPLACEMENT = 10;
const CURRENT_USER_CACHE_TTL_MS = 1000;
const REFRESH_PROTOCOL_HEADER = 'X-HMS-Refresh-Protocol';
const REFRESH_SESSION_HEADER = 'X-HMS-Refresh-Session-Id';
const REFRESH_MIGRATION_HEADER = 'X-HMS-Refresh-Migration';
const REFRESH_PROTOCOL = 'session-v2';
const RECOVERY_LOGOUT_PATH = '/api/v1/auth/hospital/session-recovery-v2';
const CSRF_COOKIE_PREFIX = 'hms-hospital-csrf-';
const SESSION_ID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
let hospitalReplacementGeneration = 0;
let hospitalReplacementController = null;
let hospitalReplacementPromise = null;
let hospitalLogoutRecoveryController = null;

const IDLE_WARNING_MINUTES = 2;
const SILENT_REFRESH_MINUTES = 2;

function isValidSessionId(value) {
  return typeof value === 'string' && SESSION_ID_PATTERN.test(value);
}

function csrfHeaders(headers, sessionId = null) {
  const cookieName = isValidSessionId(sessionId)
    ? `${CSRF_COOKIE_PREFIX}${sessionId}`
    : 'hms-csrf-token';
  const entry = document.cookie.split(';').map((part) => part.trim())
    .find((part) => part.startsWith(`${cookieName}=`));
  const token = entry?.slice(cookieName.length + 1);
  if (token) headers.set('X-CSRF-Token', decodeURIComponent(token));
  return headers;
}

function jwtSessionInfo(token) {
  try {
    const encoded = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const payload = JSON.parse(globalThis.atob(encoded.padEnd(Math.ceil(encoded.length / 4) * 4, '=')));
    return {
      sessionId: isValidSessionId(payload.sessionId) ? payload.sessionId : null,
      refreshGeneration: typeof payload.refreshGeneration === 'string' ? payload.refreshGeneration : null,
    };
  } catch {
    return { sessionId: null, refreshGeneration: null };
  }
}

function legacyJwtSessionId(token) {
  const info = jwtSessionInfo(token);
  return info.refreshGeneration ? null : info.sessionId;
}

function refreshHeaders(role, auth, legacySessionId = null) {
  const headers = new Headers({ 'Content-Type': 'application/json' });
  if (role === 'SUPER_ADMIN') return csrfHeaders(headers);

  headers.set(REFRESH_PROTOCOL_HEADER, REFRESH_PROTOCOL);
  const tokenSession = jwtSessionInfo(auth?.accessToken);
  const sessionId = isValidSessionId(auth?.sessionId)
    ? auth.sessionId
    : (tokenSession.refreshGeneration ? tokenSession.sessionId : null);
  if (isValidSessionId(sessionId)) {
    headers.set(REFRESH_SESSION_HEADER, sessionId);
    return csrfHeaders(headers, sessionId);
  }

  const hasSessionId = auth && Object.prototype.hasOwnProperty.call(auth, 'sessionId');
  if (!auth?.sessionProtocol && !hasSessionId) {
    headers.set(REFRESH_MIGRATION_HEADER, 'true');
    const migrationId = isValidSessionId(legacySessionId)
      ? legacySessionId
      : legacyJwtSessionId(auth?.accessToken);
    if (migrationId) headers.set(REFRESH_SESSION_HEADER, migrationId);
    return csrfHeaders(headers);
  }
  return headers;
}

function storedSessionId(storageKey) {
  return globalThis.sessionStorage?.getItem(`${storageKey}:session-id`) || null;
}

function eventSessionId(auth) {
  return isValidSessionId(auth?.sessionId) ? auth.sessionId : null;
}

function operationId() {
  return globalThis.crypto?.randomUUID?.() || `${Date.now()}-${Math.random()}`;
}

function recentlyCompletedHospitalLogout(sessionId) {
  const now = Date.now();
  const entries = JSON.parse(globalThis.localStorage.getItem(HOSPITAL_COMPLETED_LOGOUTS_KEY) || '{}');
  let changed = false;
  Object.entries(entries).forEach(([id, expiresAt]) => {
    if (!Number.isFinite(expiresAt) || expiresAt <= now) {
      delete entries[id];
      changed = true;
    }
  });
  if (changed) {
    globalThis.localStorage.setItem(HOSPITAL_COMPLETED_LOGOUTS_KEY, JSON.stringify(entries));
  }
  return entries[sessionId] > now;
}

function markHospitalLogoutCompleted(sessionId) {
  const now = Date.now();
  const entries = JSON.parse(globalThis.localStorage.getItem(HOSPITAL_COMPLETED_LOGOUTS_KEY) || '{}');
  Object.entries(entries).forEach(([id, expiresAt]) => {
    if (!Number.isFinite(expiresAt) || expiresAt <= now) delete entries[id];
  });
  entries[sessionId] = now + COMPLETED_LOGOUT_TTL_MS;
  globalThis.localStorage.setItem(HOSPITAL_COMPLETED_LOGOUTS_KEY, JSON.stringify(entries));
}

function abortError(signal) {
  return signal?.reason || new DOMException('Session cleanup was superseded.', 'AbortError');
}

function waitForLogoutLock(delayMs, signal) {
  return new Promise((resolve, reject) => {
    if (signal?.aborted) {
      reject(abortError(signal));
      return;
    }
    const timer = setTimeout(resolve, delayMs);
    signal?.addEventListener('abort', () => {
      clearTimeout(timer);
      reject(abortError(signal));
    }, { once: true });
  });
}

async function withHospitalLogoutLock(sessionId, signal, action) {
  const lockName = `hms-hospital-session-logout:${sessionId}`;
  const locks = globalThis.navigator?.locks;
  if (locks?.request) {
    return locks.request(lockName, { mode: 'exclusive', ...(signal ? { signal } : {}) }, action);
  }

  const key = `${HOSPITAL_LOGOUT_LOCK_PREFIX}${sessionId}`;
  const owner = operationId();
  let claim;
  while (true) {
    if (signal?.aborted) throw abortError(signal);
    const existingRaw = globalThis.localStorage.getItem(key);
    const existing = existingRaw ? JSON.parse(existingRaw) : null;
    if (!existing || existing.expiresAt <= Date.now()) {
      claim = JSON.stringify({ owner, expiresAt: Date.now() + 120_000 });
      globalThis.localStorage.setItem(key, claim);
      if (globalThis.localStorage.getItem(key) === claim) break;
    }
    await waitForLogoutLock(50 + Math.floor(Math.random() * 50), signal);
  }
  try {
    return await action();
  } finally {
    if (globalThis.localStorage.getItem(key) === claim) globalThis.localStorage.removeItem(key);
  }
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
  clearHospitalAuth();
  getSessionManager(sessionRole).setAuth({ ...auth, selectedRole: role });
  return true;
}

function clearHospitalAuth() {
  clearAuth('hms-hospital-auth');
  HOSPITAL_SESSION_ROLES.forEach((role) => {
    const storageKey = SESSION_KEYS[role];
    const manager = sessionManagers[role];
    if (manager) {
      manager.clearAuth();
    } else clearAuth(storageKey);
  });
}

function hospitalCookieSessionIds() {
  return [...new Set(document.cookie.split(';').map((part) => part.trim())
    .map((part) => part.split('=', 1)[0])
    .filter((name) => name.startsWith(CSRF_COOKIE_PREFIX))
    .map((name) => name.slice(CSRF_COOKIE_PREFIX.length))
    .filter(isValidSessionId))];
}

async function logoutHospitalSession(sessionId, signal) {
  const headers = new Headers();
  headers.set(REFRESH_PROTOCOL_HEADER, REFRESH_PROTOCOL);
  headers.set(REFRESH_SESSION_HEADER, sessionId);
  let response;
  try {
    response = await fetch(new URL(`${RECOVERY_LOGOUT_PATH}/${sessionId}/logout`, window.location.origin), {
      method: 'POST',
      headers,
      credentials: 'include',
      ...(signal ? { signal } : {}),
    });
  } catch (error) {
    if (signal?.aborted) throw abortError(signal);
    throw new Error('Unable to contact the server. Hospital logout remains pending; retry when online.');
  }
  if ([400, 401, 403, 404, 410].includes(response.status)) {
    throw Object.assign(
      new Error('Logout could not be confirmed. Please sign in again.'),
      { invalidRecoveryProof: true },
    );
  }
  if (response.status === 429) {
    const retryAfterSeconds = Number(response.headers.get('Retry-After'));
    throw Object.assign(
      new Error('Logout is rate limited; retrying after the server cooldown.'),
      { retryAfterMs: Number.isFinite(retryAfterSeconds) && retryAfterSeconds > 0
        ? retryAfterSeconds * 1000
        : 5000 },
    );
  }
  if (!response.ok) {
    throw new Error('Logout failed. Please retry.');
  }
}

function scheduleHospitalLogoutRetry(delayMs) {
  if (hospitalLogoutRetryTimer) return;
  hospitalLogoutRetryTimer = setTimeout(() => {
    hospitalLogoutRetryTimer = null;
    retryPendingHospitalLogouts().catch((error) => {
      console.error('Unable to confirm pending hospital session logout.', error);
    });
  }, delayMs);
}

function pendingHospitalLogoutIds() {
  const storage = globalThis.localStorage;
  const sessionIds = [];
  for (let index = 0; index < storage.length; index += 1) {
    const key = storage.key(index);
    if (key?.startsWith(HOSPITAL_PENDING_LOGOUT_PREFIX)) {
      const sessionId = key.slice(HOSPITAL_PENDING_LOGOUT_PREFIX.length);
      if (isValidSessionId(sessionId)) sessionIds.push(sessionId);
    }
  }
  return sessionIds;
}

function clearHospitalSessionLocally(sessionId) {
  Object.values(sessionManagers).forEach((manager) => {
    if (!manager || manager.role === 'SUPER_ADMIN') return;
    if (manager.pendingLogoutSessionId === sessionId) manager.pendingLogoutSessionId = null;
    if (manager.getOwnedSessionId() === sessionId) manager.clearLocalSession(sessionId);
  });
}

function confirmHospitalSessionRevoked(sessionId, notifyTabs) {
  clearHospitalSessionLocally(sessionId);
  if (!notifyTabs) return;
  const notifier = Object.values(sessionManagers).find((manager) => manager?.role !== 'SUPER_ADMIN');
  notifier?.broadcastLogout(sessionId, REFRESH_PROTOCOL);
}

function revokeHospitalSession(sessionId, notifyTabs = true, signal = null) {
  if (!isValidSessionId(sessionId)) {
    return Promise.reject(new Error('Unable to confirm logout for an invalid hospital session.'));
  }
  const existing = hospitalLogoutRequests.get(sessionId);
  if (existing) return existing;

  const request = (async () => {
    const key = `${HOSPITAL_PENDING_LOGOUT_PREFIX}${sessionId}`;
    globalThis.localStorage.setItem(key, 'pending');
    await withHospitalLogoutLock(sessionId, signal, async () => {
      if (recentlyCompletedHospitalLogout(sessionId)) {
        globalThis.localStorage.removeItem(key);
        return;
      }
      try {
        await logoutHospitalSession(sessionId, signal);
        markHospitalLogoutCompleted(sessionId);
        confirmHospitalSessionRevoked(sessionId, notifyTabs);
        globalThis.localStorage.removeItem(key);
      } catch (error) {
        if (error?.invalidRecoveryProof) {
          markHospitalLogoutCompleted(sessionId);
          globalThis.localStorage.removeItem(key);
        }
        if (error?.retryAfterMs) scheduleHospitalLogoutRetry(error.retryAfterMs);
        throw error;
      }
    });
  })();
  hospitalLogoutRequests.set(sessionId, request);
  return request.finally(() => hospitalLogoutRequests.delete(sessionId));
}

function retryPendingHospitalLogouts() {
  if (hospitalLogoutRecoveryPromise) return hospitalLogoutRecoveryPromise;
  const controller = new AbortController();
  hospitalLogoutRecoveryController = controller;
  const recovery = (async () => {
    const pendingSessionIds = pendingHospitalLogoutIds();
    for (const sessionId of pendingSessionIds.slice(0, MAX_OLD_SESSIONS_PER_REPLACEMENT)) {
      try {
        await revokeHospitalSession(sessionId, true, controller.signal);
      } catch (error) {
        if (!error?.invalidRecoveryProof) throw error;
      }
    }
    if (pendingHospitalLogoutIds().length > 0 && !hospitalLogoutRetryTimer) {
      scheduleHospitalLogoutRetry(60_000);
    }
  })();
  hospitalLogoutRecoveryPromise = recovery.finally(() => {
    hospitalLogoutRecoveryPromise = null;
    if (hospitalLogoutRecoveryController === controller) hospitalLogoutRecoveryController = null;
  });
  return hospitalLogoutRecoveryPromise;
}

function installHospitalLogoutRecovery() {
  if (typeof window === 'undefined' || hospitalLogoutRecoveryWindows.has(window)) return;
  hospitalLogoutRecoveryWindows.add(window);
  const retry = () => retryPendingHospitalLogouts().then(
    () => undefined,
    (error) => {
      if (error?.name !== 'AbortError') {
        console.error('Unable to confirm pending hospital session logout.', error);
      }
    },
  );
  window.addEventListener('online', retry);
  window.addEventListener('focus', retry);
  window.addEventListener('pageshow', retry);
  window.addEventListener('storage', (event) => {
    if (!event.key?.startsWith(HOSPITAL_PENDING_LOGOUT_PREFIX)) return;
    const sessionId = event.key.slice(HOSPITAL_PENDING_LOGOUT_PREFIX.length);
    if (!isValidSessionId(sessionId)) return;
    if (!event.newValue) clearHospitalSessionLocally(sessionId);
  });
  retry();
}

async function performHospitalAuthReplacement(replacementSessionId, signal) {
  const managers = HOSPITAL_SESSION_ROLES.map((role) => {
    const storageKey = SESSION_KEYS[role];
    const manager = sessionManagers[role];
    const hasTabAuth = Boolean(manager?.getAuth()?.accessToken
      || storedSessionId(storageKey)
      || globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(storageKey)));
    if (manager || hasTabAuth) return manager || getSessionManager(role);
    return null;
  }).filter(Boolean);

  const sessionIds = new Set([...hospitalCookieSessionIds(), ...pendingHospitalLogoutIds()]
    .filter((sessionId) => sessionId !== replacementSessionId));
  const pendingLogouts = [];
  managers.forEach((manager) => {
    const sessionId = manager.getOwnedSessionId();
    const hasTabAuth = Boolean(manager.getAuth()?.accessToken
      || storedSessionId(manager.storageKey)
      || globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(manager.storageKey)));
    if (!hasTabAuth) return;
    if (isValidSessionId(sessionId)) sessionIds.add(sessionId);
    else pendingLogouts.push(manager.logout());
    manager.clearLocalSession(isValidSessionId(sessionId) ? sessionId : null);
  });

  let channel = managers.find((manager) => manager.logoutChannel)?.logoutChannel;
  if (!channel && typeof BroadcastChannel !== 'undefined') {
    if (!hospitalReplacementChannel) {
      hospitalReplacementChannel = new BroadcastChannel('hms-auth-logout');
    }
    channel = hospitalReplacementChannel;
  }
  const replacementMessage = {
    type: 'HOSPITAL_LOGIN_REPLACED',
    scope: 'HOSPITAL',
    source: TAB_ID,
    eventId: operationId(),
  };
  localStorage.setItem(HOSPITAL_REPLACEMENT_STORAGE_KEY, JSON.stringify(replacementMessage));
  channel?.postMessage(replacementMessage);
  clearHospitalAuth();

  const sessionIdsToRevoke = [...sessionIds];
  sessionIdsToRevoke.forEach((sessionId) => {
    globalThis.localStorage.setItem(`${HOSPITAL_PENDING_LOGOUT_PREFIX}${sessionId}`, 'pending');
  });
  const failures = [];
  for (const sessionId of sessionIdsToRevoke.slice(0, MAX_OLD_SESSIONS_PER_REPLACEMENT)) {
    try {
      await revokeHospitalSession(sessionId, true, signal);
    } catch (error) {
      if (error?.name === 'AbortError') break;
      failures.push(error);
      if (!error?.invalidRecoveryProof) break;
    }
  }
  if (pendingHospitalLogoutIds().length > 0 && !hospitalLogoutRetryTimer) {
    scheduleHospitalLogoutRetry(60_000);
  }
  const results = await Promise.all(pendingLogouts.map((logout) => logout.then(
    () => null,
    (error) => error,
  )));
  failures.push(...results.filter(Boolean));
  failures.forEach((failure) => {
    console.error(
      'Unable to confirm logout for a previous hospital session.',
      failure instanceof Error ? failure.message : 'Unknown cleanup error',
    );
  });
}

async function replaceHospitalAuth(replacementSessionId = null) {
  const generation = ++hospitalReplacementGeneration;
  hospitalReplacementController?.abort();
  hospitalLogoutRecoveryController?.abort();
  if (hospitalLogoutRetryTimer) {
    clearTimeout(hospitalLogoutRetryTimer);
    hospitalLogoutRetryTimer = null;
  }
  const previousJobs = [hospitalReplacementPromise, hospitalLogoutRecoveryPromise]
    .filter(Boolean)
    .map((job) => job.catch(() => undefined));
  await Promise.all(previousJobs);
  if (generation !== hospitalReplacementGeneration) return;
  if (hospitalLogoutRetryTimer) {
    clearTimeout(hospitalLogoutRetryTimer);
    hospitalLogoutRetryTimer = null;
  }

  const controller = new AbortController();
  hospitalReplacementController = controller;
  const replacement = performHospitalAuthReplacement(replacementSessionId, controller.signal);
  hospitalReplacementPromise = replacement;
  try {
    await replacement;
  } finally {
    if (hospitalReplacementPromise === replacement) hospitalReplacementPromise = null;
    if (hospitalReplacementController === controller) hospitalReplacementController = null;
    if (pendingHospitalLogoutIds().length === 0 && hospitalLogoutRetryTimer) {
      clearTimeout(hospitalLogoutRetryTimer);
      hospitalLogoutRetryTimer = null;
    }
  }
}

function getStoredAuth(storageKey) {
  try {
    const stored = JSON.parse(localStorage.getItem(storageKey) || 'null');
    const tabSessionId = storedSessionId(storageKey);
    if (tabSessionId && stored?.sessionId !== tabSessionId) {
      return { sessionId: tabSessionId };
    }
    return stored;
  } catch {
    return null;
  }
}

function getAccessTokenStorageKey(storageKey) {
  return `${storageKey}:access-token`;
}

function normalizeAuth(auth) {
  if (!auth?.accessToken) return auth;
  const issuedAt = auth.issuedAt || Date.now();
  return {
    ...auth,
    issuedAt,
    sessionStartedAt: auth.sessionStartedAt || issuedAt,
    accessTokenLifetimeSeconds: auth.accessTokenLifetimeSeconds || auth.expiresIn,
    ...(isValidSessionId(auth.sessionId) ? { sessionProtocol: REFRESH_PROTOCOL } : {}),
  };
}

function setAuth(storageKey, auth) {
  const normalized = normalizeAuth(auth);
  const safeAuth = { ...(normalized || {}) };
  delete safeAuth.refreshToken;
  const metadata = { ...safeAuth };
  delete metadata.accessToken;
  localStorage.setItem(storageKey, JSON.stringify(metadata));
  const accessTokenKey = getAccessTokenStorageKey(storageKey);
  if (safeAuth.accessToken) globalThis.sessionStorage?.setItem(accessTokenKey, safeAuth.accessToken);
  else globalThis.sessionStorage?.removeItem(accessTokenKey);
  if (isValidSessionId(safeAuth.sessionId)) {
    globalThis.sessionStorage?.setItem(`${storageKey}:session-id`, safeAuth.sessionId);
  } else {
    globalThis.sessionStorage?.removeItem(`${storageKey}:session-id`);
  }
  const role = Object.keys(SESSION_KEYS).find((key) => SESSION_KEYS[key] === storageKey);
  if (role && sessionManagers[role]) sessionManagers[role].auth = safeAuth ? { ...safeAuth } : null;
  return safeAuth;
}

function clearAuth(storageKey, sessionId = null) {
  const role = Object.keys(SESSION_KEYS).find((key) => SESSION_KEYS[key] === storageKey);
  const storedTabSessionId = storedSessionId(storageKey);
  const expectedSessionId = sessionId || storedTabSessionId;
  let metadata = null;
  try {
    metadata = JSON.parse(localStorage.getItem(storageKey) || 'null');
  } catch {
    metadata = null;
  }
  if (role === 'SUPER_ADMIN') {
    localStorage.removeItem(storageKey);
  } else if (expectedSessionId
    ? (!metadata?.sessionId || metadata.sessionId === expectedSessionId)
    : !metadata?.sessionId) {
    localStorage.removeItem(storageKey);
  }
  if (!sessionId || !storedTabSessionId || storedTabSessionId === sessionId) {
    globalThis.sessionStorage?.removeItem(getAccessTokenStorageKey(storageKey));
    globalThis.sessionStorage?.removeItem(`${storageKey}:session-id`);
  }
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

function backendRoleForSession(role) {
  return {
    LABORATORY: 'LABORATORY_STAFF',
    RADIOLOGY: 'RADIOLOGY_STAFF',
  }[role] || role;
}

function currentUserSessionKey(auth) {
  return isValidSessionId(auth?.sessionId) ? auth.sessionId : auth?.accessToken;
}

class SessionManager {
  constructor(storageKey, role) {
    this.storageKey = storageKey;
    this.role = role;
    this.refreshPromise = null;
    this.bootstrapPromise = null;
    this.auth = null;
    this.sessionGeneration = 0;
    this.currentUserRequest = null;
    this.inFlightRequests = new Set();
    this.listeners = [];
    this.refreshWaiters = [];
    this.peerRecoveryPromises = new Map();
    this.peerRefreshSuccesses = new Map();
    this.remoteRefreshVersion = 0;
    this.lastRecoveryError = null;
    this.pendingLogoutSessionId = null;
    this.lastHospitalReplacementEventId = null;
    this.logoutChannel = null;
    if (typeof BroadcastChannel !== 'undefined') {
      this.logoutChannel = new BroadcastChannel('hms-auth-logout');
      this.logoutChannel.addEventListener('message', (event) => this.handleBroadcastMessage(event.data || {}));
    }
    if (typeof window !== 'undefined' && typeof window.addEventListener === 'function') {
      if (this.role !== 'SUPER_ADMIN') installHospitalLogoutRecovery();
      window.addEventListener('storage', (event) => {
        if (event.key !== HOSPITAL_REPLACEMENT_STORAGE_KEY || !event.newValue) return;
        try {
          this.handleBroadcastMessage(JSON.parse(event.newValue));
        } catch {
          return;
        }
      });
    }
  }

  getAuth() {
    return this.auth;
  }

  getEventSessionId() {
    const stored = getStoredAuth(this.storageKey);
    const token = this.auth?.accessToken
      || globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(this.storageKey));
    return this.getOwnedSessionId() || eventSessionId(stored);
  }

  getOwnedSessionId() {
    const token = this.auth?.accessToken
      || globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(this.storageKey));
    return eventSessionId(this.auth) || storedSessionId(this.storageKey)
      || jwtSessionInfo(token).sessionId;
  }

  handleBroadcastMessage(message) {
    const {
      type, scope, source, sessionId, operationId: refreshOperationId, status, eventId,
    } = message;
    if (source === TAB_ID) return;

    if (type === 'HOSPITAL_LOGIN_REPLACED' && scope === 'HOSPITAL' && this.role !== 'SUPER_ADMIN') {
      if (eventId && this.lastHospitalReplacementEventId === eventId) return;
      this.lastHospitalReplacementEventId = eventId || null;
      const currentSessionId = this.getOwnedSessionId();
      this.clearLocalSession(isValidSessionId(currentSessionId) ? currentSessionId : null);
      const hostType = resolveHostname(window.location.host).type;
      const loginPath = loginPathForRole(this.role, hostType);
      const currentRole = getSessionRoleForPath(hostType, window.location.pathname);
      if (loginPath && currentRole === this.role && window.location.pathname !== loginPath) {
        window.location.replace(loginPath);
      }
      return;
    }

    if (this.role !== 'SUPER_ADMIN' && isValidSessionId(sessionId)
        && ['REFRESH_SUCCEEDED', 'REFRESH_FAILED'].includes(type)
        && this.getEventSessionId() === sessionId) {
      if (type === 'REFRESH_SUCCEEDED') {
        this.peerRefreshSuccesses.set(sessionId, refreshOperationId);
        this.remoteRefreshVersion += 1;
        this.refreshWaiters.forEach((waiter) => {
          if (waiter.sessionId === sessionId && waiter.operationId !== refreshOperationId) waiter.resolve(true);
        });
        const recovery = this.recoverHospitalAccess(sessionId, refreshOperationId, true);
        recovery.then(
          () => {},
          (error) => {
            this.lastRecoveryError = error;
          },
        );
      } else if (status === 'invalid') {
        this.clearLocalSession(sessionId);
        this.redirectToLogin();
      }
      return;
    }

    if (!['LOGGED_OUT', 'SESSION_REPLACED'].includes(type)) return;
    if (type === 'SESSION_REPLACED' && this.role === 'SUPER_ADMIN') return;
    if (scope === 'SUPER_ADMIN' && this.role !== 'SUPER_ADMIN') return;
    if (scope === 'HOSPITAL' && this.role === 'SUPER_ADMIN') return;
    if (type === 'SESSION_REPLACED' && !isValidSessionId(sessionId)) return;
    if (isValidSessionId(sessionId)) {
      if (this.role === 'SUPER_ADMIN' || this.getEventSessionId() !== sessionId) return;
      this.clearLocalSession(sessionId);
    } else {
      this.clearLocalSession();
    }
    const hostType = resolveHostname(window.location.host).type;
    const loginPath = loginPathForRole(this.role, hostType);
    const currentRole = getSessionRoleForPath(hostType, window.location.pathname);
    if (loginPath && currentRole === this.role && window.location.pathname !== loginPath) {
      if (this.role === 'SUPER_ADMIN') window.location.assign(loginPath);
      else window.location.replace(loginPath);
    }
  }

  redirectToLogin() {
    const hostType = resolveHostname(window.location.host).type;
    const loginPath = loginPathForRole(this.role, hostType);
    if (!loginPath) return;
    if (this.role === 'SUPER_ADMIN') window.location.assign(loginPath);
    else window.location.replace(loginPath);
  }

  setAuth(auth) {
    const previousSessionKey = currentUserSessionKey(this.auth);
    this.auth = setAuth(this.storageKey, auth);
    if (currentUserSessionKey(this.auth) !== previousSessionKey) {
      this.currentUserRequest = null;
    }
    this.notifyListeners(this.auth);
  }

  clearAuth(expectedSessionId = null) {
    const activeSessionId = this.getOwnedSessionId();
    if (expectedSessionId && activeSessionId && expectedSessionId !== activeSessionId) return;
    this.sessionGeneration += 1;
    this.inFlightRequests.forEach((controller) => controller.abort());
    this.inFlightRequests.clear();
    this.currentUserRequest = null;
    const clearedSessionId = expectedSessionId || activeSessionId;
    if (clearedSessionId) this.peerRefreshSuccesses.delete(clearedSessionId);
    else this.peerRefreshSuccesses.clear();
    clearAuth(this.storageKey, expectedSessionId || activeSessionId);
    this.auth = null;
    this.notifyListeners(null);
  }

  broadcastRefresh(type, sessionId, refreshOperationId, status) {
    if (this.role !== 'SUPER_ADMIN' && this.logoutChannel && isValidSessionId(sessionId)) {
      this.logoutChannel.postMessage({
        type,
        sessionId,
        operationId: refreshOperationId,
        status,
        source: TAB_ID,
      });
    }
  }

  waitForPeerRefresh(sessionId, refreshOperationId) {
    return new Promise((resolve) => {
      const waiter = {
        sessionId,
        operationId: refreshOperationId,
        resolve: (value) => {
          clearTimeout(timer);
          this.refreshWaiters = this.refreshWaiters.filter((item) => item !== waiter);
          resolve(value);
        },
      };
      const timer = setTimeout(() => waiter.resolve(false), 2500);
      this.refreshWaiters.push(waiter);
    });
  }

  recoverHospitalAccess(sessionId, refreshOperationId, fromPeer = false) {
    const existing = this.peerRecoveryPromises.get(sessionId);
    if (existing && (!fromPeer || existing.operationId === refreshOperationId)) return existing.promise;
    let stored = getStoredAuth(this.storageKey);
    const storedAccessToken = globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(this.storageKey))
      || stored?.accessToken;
    const tokenSession = jwtSessionInfo(storedAccessToken);
    if (!stored?.sessionProtocol && stored?.sessionId && tokenSession.sessionId
        && stored.sessionId !== tokenSession.sessionId) {
      stored = { ...stored };
      delete stored.sessionId;
    }
    const auth = this.getAuth() || (stored ? { ...stored, accessToken: storedAccessToken } : null);
    const canAdoptLegacySession = !auth?.sessionId
      && jwtSessionInfo(auth?.accessToken).sessionId === sessionId;
    if (this.role === 'SUPER_ADMIN'
        || (auth?.sessionId !== sessionId && !canAdoptLegacySession)) {
      return Promise.resolve(null);
    }

    const generation = this.sessionGeneration;
    const remoteRefreshVersion = this.remoteRefreshVersion;
    const sessionAuth = canAdoptLegacySession
      ? { ...auth, sessionId, sessionProtocol: REFRESH_PROTOCOL }
      : auth;
    const controller = new AbortController();
    this.inFlightRequests.add(controller);
    const recovery = (async () => {
      try {
        const response = await fetch('/api/v1/auth/session-access', {
          method: 'POST',
          headers: refreshHeaders(this.role, sessionAuth),
          credentials: 'include',
          signal: controller.signal,
        });
        if (generation !== this.sessionGeneration
            || this.getEventSessionId() !== sessionId) return null;
        if (!response.ok) {
          if (response.status === 401 || response.status === 403) {
            this.clearLocalSession(sessionId);
            this.redirectToLogin();
          }
          return null;
        }
        const body = await response.json();
        const newAuth = body?.data;
        if (!newAuth?.accessToken || response.headers.get(REFRESH_SESSION_HEADER) !== sessionId) {
          this.clearLocalSession(sessionId);
          this.redirectToLogin();
          return null;
        }
        if (remoteRefreshVersion !== this.remoteRefreshVersion) return this.getAuth();
        this.setAuth({
          ...auth,
          ...this.getAuth(),
          ...newAuth,
          sessionId,
          sessionProtocol: REFRESH_PROTOCOL,
          issuedAt: Date.now(),
        });
        this.peerRefreshSuccesses.delete(sessionId);
        return this.getAuth();
      } finally {
        this.inFlightRequests.delete(controller);
      }
    })();
    const entry = { operationId: refreshOperationId, promise: recovery };
    this.peerRecoveryPromises.set(sessionId, entry);
    recovery.then(
      () => {
        if (this.peerRecoveryPromises.get(sessionId) === entry) this.peerRecoveryPromises.delete(sessionId);
      },
      () => {
        if (this.peerRecoveryPromises.get(sessionId) === entry) this.peerRecoveryPromises.delete(sessionId);
      },
    );
    return recovery;
  }

  async bootstrap() {
    if (this.auth?.accessToken) return this.auth;
    if (this.bootstrapPromise) return this.bootstrapPromise;
    const generation = this.sessionGeneration;
    let stored = getStoredAuth(this.storageKey);
    const storedAccessToken = globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(this.storageKey))
      || stored?.accessToken;
    const tokenSession = jwtSessionInfo(storedAccessToken);
    if (this.role !== 'SUPER_ADMIN'
        && ((stored && Object.prototype.hasOwnProperty.call(stored, 'sessionId')
            && stored.sessionId != null && !isValidSessionId(stored.sessionId))
          || (stored?.sessionProtocol && !isValidSessionId(stored.sessionId)))) {
      this.clearLocalSession();
      return null;
    }
    if (this.role !== 'SUPER_ADMIN' && stored?.sessionProtocol
        && tokenSession.sessionId && tokenSession.sessionId !== stored.sessionId) {
      this.clearLocalSession(stored.sessionId);
      return null;
    }
    if (this.role !== 'SUPER_ADMIN' && !stored?.sessionProtocol
        && stored?.sessionId && tokenSession.sessionId
        && tokenSession.sessionId !== stored.sessionId) {
      stored = { ...stored };
      delete stored.sessionId;
    }
    const legacySessionId = tokenSession.refreshGeneration ? null : tokenSession.sessionId;
    const expectedSessionId = isValidSessionId(stored?.sessionId)
      ? stored.sessionId
      : (tokenSession.refreshGeneration ? tokenSession.sessionId : null);
    let restoredAuth = null;
    if (storedAccessToken) {
      restoredAuth = normalizeAuth({
        ...stored,
        accessToken: storedAccessToken,
        ...(tokenSession.refreshGeneration && !stored?.sessionId
          ? { sessionId: tokenSession.sessionId, sessionProtocol: REFRESH_PROTOCOL }
          : {}),
      });
      if (getTokenExpiry(restoredAuth) > Date.now()) {
        if (generation === this.sessionGeneration) this.setAuth(restoredAuth);
        return this.auth;
      }
    }
    this.bootstrapPromise = (async () => {
      const requestController = new AbortController();
      this.inFlightRequests.add(requestController);
      const refreshOperationId = operationId();
      const coordinatedSessionId = expectedSessionId || legacySessionId;
      const startingRemoteRefreshVersion = this.remoteRefreshVersion;
      try {
        this.broadcastRefresh('REFRESH_STARTED', coordinatedSessionId, refreshOperationId);
        const response = await fetch('/api/v1/auth/refresh', {
          method: 'POST',
          headers: refreshHeaders(this.role, { ...stored, accessToken: storedAccessToken }, legacySessionId),
          credentials: 'include',
          signal: requestController.signal,
        });
        if (generation !== this.sessionGeneration) return null;
        if (!response.ok) {
          const error = await response.clone().json().catch(() => null);
          if (error?.error?.code === 'AUTH_REFRESH_TOKEN_STALE'
              && isValidSessionId(coordinatedSessionId)) {
            this.broadcastRefresh('REFRESH_FAILED', coordinatedSessionId, refreshOperationId, 'stale');
            if (!this.peerRefreshSuccesses.has(coordinatedSessionId)) {
              await this.waitForPeerRefresh(coordinatedSessionId, refreshOperationId);
            }
            if (generation !== this.sessionGeneration) return null;
            if (this.auth?.accessToken && this.auth.accessToken !== storedAccessToken) return this.auth;
            const pendingRecovery = this.peerRecoveryPromises.get(coordinatedSessionId);
            const recovered = pendingRecovery
              ? await pendingRecovery.promise
              : this.remoteRefreshVersion !== startingRemoteRefreshVersion
                ? null
                : await this.recoverHospitalAccess(coordinatedSessionId, refreshOperationId);
            if (recovered) return recovered;
            if (this.peerRefreshSuccesses.has(coordinatedSessionId)) {
              if (!this.auth?.accessToken && restoredAuth?.accessToken) this.setAuth(restoredAuth);
              return this.auth;
            }
          } else {
            this.broadcastRefresh(
              'REFRESH_FAILED',
              coordinatedSessionId,
              refreshOperationId,
              response.status === 401 || response.status === 403 ? 'invalid' : 'unavailable',
            );
          }
          this.clearLocalSession(storedSessionId(this.storageKey));
          return this.auth?.accessToken ? this.auth : null;
        }
        const body = await response.json();
        const auth = body?.data;
        if (!auth?.accessToken || generation !== this.sessionGeneration) return null;
        const responseSessionId = response.headers.get(REFRESH_SESSION_HEADER);
        if (this.role !== 'SUPER_ADMIN' && !isValidSessionId(responseSessionId)) {
          this.broadcastRefresh('REFRESH_FAILED', coordinatedSessionId, refreshOperationId, 'invalid');
          this.clearLocalSession(storedSessionId(this.storageKey));
          return null;
        }
        if (this.role !== 'SUPER_ADMIN' && isValidSessionId(expectedSessionId)
            && responseSessionId !== expectedSessionId) {
          this.broadcastRefresh('REFRESH_FAILED', expectedSessionId, refreshOperationId, 'invalid');
          this.clearLocalSession(expectedSessionId);
          return null;
        }
        const hydrated = normalizeAuth({
          ...stored,
          ...auth,
          ...(this.role !== 'SUPER_ADMIN'
            ? { sessionId: responseSessionId, sessionProtocol: REFRESH_PROTOCOL }
            : {}),
          issuedAt: Date.now(),
          sessionStartedAt: stored?.sessionStartedAt || stored?.issuedAt || Date.now(),
          lastActivityAt: stored?.lastActivityAt || Date.now(),
        });
        this.setAuth(hydrated);
        if (this.role !== 'SUPER_ADMIN') this.peerRefreshSuccesses.delete(responseSessionId);
        this.broadcastRefresh('REFRESH_SUCCEEDED', responseSessionId, refreshOperationId);
        return hydrated;
      } finally {
        this.inFlightRequests.delete(requestController);
        this.bootstrapPromise = null;
      }
    })();
    return this.bootstrapPromise;
  }

  async verifySession() {
    const auth = await this.bootstrap();
    if (!auth?.accessToken) return null;
    const generation = this.sessionGeneration;
    const { ok, body } = await this.getCurrentUser();
    if (generation !== this.sessionGeneration) return null;
    if (!ok) {
      const sessionId = this.role === 'SUPER_ADMIN' ? null : this.getOwnedSessionId();
      if (sessionId && this.peerRefreshSuccesses.has(sessionId)) return null;
      this.clearLocalSession();
      return null;
    }
    if (generation !== this.sessionGeneration) return null;
    const user = body?.success === true ? body.data : null;
    if (!user?.id || !Array.isArray(user.roles) || !Array.isArray(user.permissions)
        || !user.roles.includes(backendRoleForSession(this.role))) {
      this.clearLocalSession();
      return null;
    }
    const verifiedAuth = {
      ...this.auth,
      user: { ...this.auth?.user, ...user },
      roles: user.roles,
      permissions: user.permissions,
      features: user.features || [],
    };
    this.setAuth(verifiedAuth);
    if (this.role !== 'SUPER_ADMIN') this.peerRefreshSuccesses.delete(this.getOwnedSessionId());
    return this.auth;
  }

  getCurrentUser() {
    const key = `${this.sessionGeneration}:${currentUserSessionKey(this.getAuth()) || ''}`;
    const cached = this.currentUserRequest;
    if (cached?.key === key && cached.expiresAt > Date.now()) return cached.promise;

    const entry = { key, expiresAt: Infinity, promise: null };
    entry.promise = this.apiFetch('/api/v1/me')
      .then(async (response) => ({
        ok: response.ok,
        status: response.status,
        body: await response.json(),
      }))
      .then((result) => {
        if (result.ok && result.body?.success === true) {
          entry.expiresAt = Date.now() + CURRENT_USER_CACHE_TTL_MS;
        } else if (this.currentUserRequest === entry) {
          this.currentUserRequest = null;
        }
        return result;
      })
      .catch((error) => {
        if (this.currentUserRequest === entry) this.currentUserRequest = null;
        throw error;
      });
    this.currentUserRequest = entry;
    return entry.promise;
  }

  async logout() {
    const auth = this.getAuth() || getStoredAuth(this.storageKey);
    const sessionId = this.getOwnedSessionId()
      || this.pendingLogoutSessionId
      || (isValidSessionId(auth?.sessionId) ? auth.sessionId : null);
    const hospitalV2 = this.role !== 'SUPER_ADMIN'
      && (auth?.sessionProtocol === REFRESH_PROTOCOL || isValidSessionId(sessionId));
    if (hospitalV2) {
      this.pendingLogoutSessionId = sessionId;
      this.clearLocalSession(sessionId);
      if (!isValidSessionId(sessionId)) {
        throw new Error('Logout could not be confirmed because the hospital session ID is unavailable.');
      }
      await revokeHospitalSession(sessionId, false);
      this.pendingLogoutSessionId = null;
      this.broadcastLogout(sessionId, REFRESH_PROTOCOL);
      return;
    }
    const accessToken = this.getAuth()?.accessToken
      || globalThis.sessionStorage?.getItem(getAccessTokenStorageKey(this.storageKey))
      || auth?.accessToken;
    try {
      const headers = new Headers({ 'Content-Type': 'application/json' });
      if (this.role === 'SUPER_ADMIN') {
        csrfHeaders(headers);
      } else if (auth?.sessionProtocol === REFRESH_PROTOCOL || isValidSessionId(sessionId)) {
        headers.set(REFRESH_PROTOCOL_HEADER, REFRESH_PROTOCOL);
        const selectedSessionId = isValidSessionId(auth?.sessionId) ? auth.sessionId : sessionId;
        if (isValidSessionId(selectedSessionId)) {
          headers.set(REFRESH_SESSION_HEADER, selectedSessionId);
          csrfHeaders(headers, selectedSessionId);
        }
      } else {
        csrfHeaders(headers);
      }
      if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);
      const response = await fetch(new URL('/api/v1/auth/logout', window.location.origin), {
        method: 'POST',
        headers,
        credentials: 'include',
      });
      if (!response.ok) {
        throw new Error(response.status === 401 || response.status === 403
          ? 'Logout could not be confirmed by the server.'
          : 'Logout failed. Please retry.');
      }
      this.clearLocalSession(sessionId);
      this.broadcastLogout(sessionId, auth?.sessionProtocol);
    } catch (error) {
      this.clearLocalSession(sessionId);
      this.broadcastLogout(sessionId, auth?.sessionProtocol);
      throw new Error(error.message || 'Unable to contact the server. Please retry logout.');
    }
  }

  broadcastLogout(sessionId = null, sessionProtocol = null) {
    if (this.role !== 'SUPER_ADMIN' && sessionProtocol === REFRESH_PROTOCOL
        && !isValidSessionId(sessionId)) return;
    if (this.logoutChannel) {
      this.logoutChannel.postMessage({
        type: 'LOGGED_OUT',
        ...(this.role !== 'SUPER_ADMIN' && isValidSessionId(sessionId)
          ? { sessionId }
          : { scope: this.role === 'SUPER_ADMIN' ? 'SUPER_ADMIN' : 'HOSPITAL' }),
        source: TAB_ID,
      });
    }
  }

  clearLocalSession(sessionId = this.getOwnedSessionId()) {
    if (this.role === 'SUPER_ADMIN') this.clearAuth();
    else this.clearAuth(sessionId);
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

  async silentRefresh(force = false) {
    if (this.refreshPromise) return this.refreshPromise;
    const auth = this.getAuth() || await this.bootstrap();
    if (!auth) return null;
    if (!force && !shouldSilentRefresh(auth)) return null;
    if (this.role !== 'SUPER_ADMIN' && auth.sessionProtocol && !isValidSessionId(auth.sessionId)) {
      this.clearLocalSession();
      return null;
    }

    const tokenSession = jwtSessionInfo(auth.accessToken);
    const sessionId = eventSessionId(auth) || tokenSession.sessionId;
    const existingRecovery = sessionId && this.peerRecoveryPromises.get(sessionId);
    if (existingRecovery) return existingRecovery.promise;
    const refreshOperationId = operationId();
    const generation = this.sessionGeneration;
    const startingAccessToken = auth.accessToken;
    const startingRemoteRefreshVersion = this.remoteRefreshVersion;
    const refreshTokenSession = jwtSessionInfo(startingAccessToken);
    const migrationSessionId = refreshTokenSession.refreshGeneration ? null : refreshTokenSession.sessionId;
    const expectedSessionId = isValidSessionId(auth.sessionId)
      ? auth.sessionId
      : (refreshTokenSession.refreshGeneration ? refreshTokenSession.sessionId : migrationSessionId);

    this.refreshPromise = (async () => {
      const requestController = new AbortController();
      this.inFlightRequests.add(requestController);
      try {
        this.broadcastRefresh('REFRESH_STARTED', sessionId, refreshOperationId);
        const response = await fetch('/api/v1/auth/refresh', {
          method: 'POST',
          headers: refreshHeaders(this.role, auth, migrationSessionId),
          credentials: 'include',
          signal: requestController.signal,
        });
        if (generation !== this.sessionGeneration) return null;
        if (!response.ok) {
          const error = await response.clone().json().catch(() => null);
          const code = error?.error?.code;
          if (this.auth?.accessToken && this.auth.accessToken !== startingAccessToken) return this.auth;
          if (code === 'AUTH_REFRESH_TOKEN_STALE' && isValidSessionId(sessionId)) {
            this.broadcastRefresh('REFRESH_FAILED', sessionId, refreshOperationId, 'stale');
            if (!this.peerRefreshSuccesses.has(sessionId)) {
              await this.waitForPeerRefresh(sessionId, refreshOperationId);
            }
            if (generation !== this.sessionGeneration) return null;
            if (this.auth?.accessToken && this.auth.accessToken !== startingAccessToken) return this.auth;
            const pendingRecovery = this.peerRecoveryPromises.get(sessionId);
            const recovered = pendingRecovery
              ? await pendingRecovery.promise
              : this.remoteRefreshVersion !== startingRemoteRefreshVersion
                ? null
                : await this.recoverHospitalAccess(sessionId, refreshOperationId);
            if (recovered) return recovered;
            if (this.peerRefreshSuccesses.has(sessionId)) return this.getAuth() || auth;
            this.clearLocalSession(sessionId);
            return null;
          }
          const failureStatus = response.status === 401 || response.status === 403 ? 'invalid' : 'unavailable';
          this.broadcastRefresh('REFRESH_FAILED', sessionId, refreshOperationId, failureStatus);
          if (failureStatus === 'invalid') this.clearLocalSession(sessionId);
          return null;
        }
        const body = await response.json();
        const newAuth = body?.data;
        if (!newAuth?.accessToken || generation !== this.sessionGeneration) {
          if (generation !== this.sessionGeneration) return null;
          this.broadcastRefresh('REFRESH_FAILED', sessionId, refreshOperationId, 'invalid');
          this.clearLocalSession(sessionId);
          return null;
        }
        const responseSessionId = response.headers.get(REFRESH_SESSION_HEADER);
        if (this.role !== 'SUPER_ADMIN'
            && (!isValidSessionId(responseSessionId)
              || (isValidSessionId(expectedSessionId) && responseSessionId !== expectedSessionId))) {
          this.broadcastRefresh('REFRESH_FAILED', sessionId, refreshOperationId, 'invalid');
          this.clearLocalSession(sessionId);
          return null;
        }
        const refreshedAuth = {
          ...newAuth,
          ...(this.role !== 'SUPER_ADMIN'
            ? { sessionId: responseSessionId, sessionProtocol: REFRESH_PROTOCOL }
            : {}),
          issuedAt: Date.now(),
          sessionStartedAt: auth.sessionStartedAt || auth.issuedAt || Date.now(),
          lastActivityAt: auth.lastActivityAt || Date.now(),
        };
        this.setAuth(refreshedAuth);
        if (this.role !== 'SUPER_ADMIN') this.peerRefreshSuccesses.delete(responseSessionId);
        this.broadcastRefresh(
          'REFRESH_SUCCEEDED',
          this.role === 'SUPER_ADMIN' ? null : responseSessionId,
          refreshOperationId,
        );
        return this.auth;
      } finally {
        this.inFlightRequests.delete(requestController);
        this.refreshPromise = null;
      }
    })();
    return this.refreshPromise;
  }

  async apiFetch(path, options = {}) {
    const auth = this.getAuth();
    const headers = new Headers(options.headers || {});
    if (typeof options.body === 'string' && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    csrfHeaders(headers, auth?.sessionId);
    if (/^(?:[a-z][a-z\d+.-]*:|\/\/)/i.test(path)) {
      throw new Error('API requests must use the current HMS origin.');
    }
    const requestUrl = new URL(path.startsWith('/') ? path : `/${path}`, window.location.origin);
    if (requestUrl.origin !== window.location.origin) {
      throw new Error('API requests must use the current HMS origin.');
    }
    const isLoginRequest = requestUrl.pathname === '/api/v1/auth/login';

    const generation = this.sessionGeneration;
    const requestController = new AbortController();
    const externalSignal = options.signal;
    const abortRequest = () => requestController.abort(externalSignal?.reason);
    if (externalSignal?.aborted) abortRequest();
    else externalSignal?.addEventListener('abort', abortRequest, { once: true });
    this.inFlightRequests.add(requestController);

    if (isLoginRequest) {
      headers.delete('Authorization');
    } else if (auth?.accessToken) {
      headers.set('Authorization', `Bearer ${auth.accessToken}`);
    }

    this.recordActivity();

    try {
      const requestOptions = {
        ...options,
        headers,
        signal: requestController.signal,
        credentials: 'include',
      };
      let response = await fetch(requestUrl, requestOptions);
      if (generation !== this.sessionGeneration) {
        if (!this.getAuth()) this.redirectToLogin();
        return new Response(null, { status: 401 });
      }

      if (response.status === 401 && !isLoginRequest && path !== '/api/v1/auth/refresh') {
        const requestSessionId = this.role === 'SUPER_ADMIN' ? null : this.getOwnedSessionId();
        const currentAuth = this.getAuth();
        const refreshed = currentAuth?.accessToken && currentAuth.accessToken !== auth?.accessToken
          ? currentAuth
          : await this.silentRefresh(this.role !== 'SUPER_ADMIN');
        if (generation !== this.sessionGeneration) {
          if (!this.getAuth()) this.redirectToLogin();
          return new Response(null, { status: 401 });
        }
        const peerRefreshPending = requestSessionId
          && this.peerRefreshSuccesses.has(requestSessionId);
        if (peerRefreshPending && (!refreshed || refreshed.accessToken === auth?.accessToken)) {
          return response;
        }
        if (refreshed) {
          headers.set('Authorization', `Bearer ${refreshed.accessToken}`);
          response = await fetch(requestUrl, requestOptions);
          if (generation !== this.sessionGeneration) {
            if (!this.getAuth()) this.redirectToLogin();
            return new Response(null, { status: 401 });
          }
        }
        if (!refreshed || response.status === 401) {
          const currentAuthAfterRetry = this.getAuth();
          const peerRefreshStillPending = requestSessionId
            && this.peerRefreshSuccesses.has(requestSessionId);
          const newerHospitalAccess = this.role !== 'SUPER_ADMIN'
            && currentAuthAfterRetry?.accessToken
            && currentAuthAfterRetry.accessToken !== refreshed?.accessToken;
          if (!peerRefreshStillPending && !newerHospitalAccess) {
            this.clearLocalSession();
            this.redirectToLogin();
          }
        }
      }

      const revokedSession = path.match(/^\/api\/v1\/auth\/sessions\/([0-9a-f-]+)$/i)?.[1];
      if (response.ok && options.method?.toUpperCase() === 'DELETE'
          && isValidSessionId(revokedSession) && this.role !== 'SUPER_ADMIN') {
        this.broadcastLogout(revokedSession, this.auth?.sessionProtocol);
        if (this.getOwnedSessionId() === revokedSession) {
          this.clearLocalSession(revokedSession);
          this.redirectToLogin();
        }
      }

      return response;
    } finally {
      this.inFlightRequests.delete(requestController);
      externalSignal?.removeEventListener('abort', abortRequest);
    }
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
  clearHospitalAuth, replaceHospitalAuth, setHospitalRoleAuth, hasSessionPermission, getSessionRoleForPath,
  getStoredAuth as getAuth,
};
