const API_URL = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '');
const AUTH_STORAGE_KEY = 'hms-super-admin-auth';

import { getSessionManager, SESSION_KEYS } from './sessionManager';

const superAdminSession = getSessionManager('SUPER_ADMIN');

function apiUrl(path) {
  return `${API_URL}${path.startsWith('/') ? path : `/${path}`}`;
}

function clearSuperAdminAuth() {
  superAdminSession.clearAuth();
}

function apiFetch(path, options = {}) {
  const headers = new Headers(options.headers || {});
  const requestUrl = new URL(apiUrl(path), window.location.origin);
  const isApiRequest = requestUrl.origin === window.location.origin || (API_URL && requestUrl.origin === API_URL);

  if (isApiRequest) {
    const auth = superAdminSession.getAuth();
    if (auth?.accessToken) headers.set('Authorization', `Bearer ${auth.accessToken}`);
  }

  superAdminSession.recordActivity();

  return fetch(requestUrl, { ...options, headers }).then(async (response) => {
    if (response.status === 401 && path !== '/api/v1/auth/login' && path !== '/api/v1/auth/refresh') {
      const refreshed = await superAdminSession.silentRefresh();
      if (refreshed) {
        headers.set('Authorization', `Bearer ${refreshed.accessToken}`);
        return fetch(requestUrl, { ...options, headers });
      }
      superAdminSession.clearAuth();
      if (window.location.pathname.startsWith('/super-admin')) {
        window.location.assign('/super-admin/login');
      }
    }
    return response;
  });
}

export { apiFetch, apiUrl, clearSuperAdminAuth, superAdminSession };
