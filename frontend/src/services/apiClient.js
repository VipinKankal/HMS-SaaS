const API_URL = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '');
const AUTH_STORAGE_KEY = 'hms-super-admin-auth';

function apiUrl(path) {
  return `${API_URL}${path.startsWith('/') ? path : `/${path}`}`;
}

function clearSuperAdminAuth() {
  localStorage.removeItem(AUTH_STORAGE_KEY);
}

function apiFetch(path, options = {}) {
  const headers = new Headers(options.headers || {});
  const isApiRequest = new URL(apiUrl(path), window.location.origin).origin === API_URL;
  if (isApiRequest) {
    try {
      const auth = JSON.parse(localStorage.getItem(AUTH_STORAGE_KEY) || 'null');
      if (auth?.accessToken) headers.set('Authorization', `Bearer ${auth.accessToken}`);
    } catch {
      // Ignore malformed local auth state; the server will reject protected requests.
    }
  }
  return fetch(apiUrl(path), { ...options, headers }).then((response) => {
    if (response.status === 401 && path !== '/api/v1/auth/login') {
      clearSuperAdminAuth();
      if (window.location.pathname.startsWith('/super-admin')) {
        window.location.assign('/super-admin/login');
      }
    }
    return response;
  });
}

export { apiFetch, apiUrl, clearSuperAdminAuth };
