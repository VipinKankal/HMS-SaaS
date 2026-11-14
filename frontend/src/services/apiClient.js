import { resolveHostname } from './hostnameResolver.js';
import { getSessionManager , getSessionRoleForPath } from './sessionManager.js';

const superAdminSession = getSessionManager('SUPER_ADMIN');

function currentSession() {
  const hostType = resolveHostname(window.location.host).type;
  return getSessionManager(getSessionRoleForPath(hostType, window.location.pathname));
}

function apiUrl(path) {
  return path.startsWith('/') ? path : `/${path}`;
}

function clearSuperAdminAuth() {
  superAdminSession.clearAuth();
}

function apiFetch(path, options = {}) {
  return currentSession().apiFetch(path, options);
}

export { apiUrl, apiFetch, superAdminSession, clearSuperAdminAuth };
