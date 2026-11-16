import { SESSION_KEYS, getSessionManager } from './sessionManager.js';

const AUTH_STORAGE_KEYS = SESSION_KEYS;

function roleAuthKey(role) {
  return AUTH_STORAGE_KEYS[role] || AUTH_STORAGE_KEYS.RECEPTIONIST;
}

function apiUrl(path) {
  return path.startsWith('/') ? path : `/${path}`;
}

function clearRoleAuth(role) {
  getSessionManager(role).clearAuth();
}

function roleApiFetch(role, path, options = {}) {
  return getSessionManager(role).apiFetch(path, options);
}

export { apiUrl, roleAuthKey, roleApiFetch, clearRoleAuth, AUTH_STORAGE_KEYS };
