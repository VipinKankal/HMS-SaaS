const API_URL = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '');
const AUTH_STORAGE_KEYS = {
  DOCTOR: 'hms-doctor-auth',
  LABORATORY: 'hms-laboratory-auth',
  RADIOLOGY: 'hms-radiology-auth',
  RECEPTIONIST: 'hms-receptionist-auth',
};

function roleAuthKey(role) {
  return AUTH_STORAGE_KEYS[role] || AUTH_STORAGE_KEYS.RECEPTIONIST;
}

function apiUrl(path) {
  return `${API_URL}${path.startsWith('/') ? path : `/${path}`}`;
}

function clearRoleAuth(role) {
  localStorage.removeItem(roleAuthKey(role));
}

function roleApiFetch(role, path, options = {}) {
  const headers = new Headers(options.headers || {});
  const requestUrl = new URL(apiUrl(path), window.location.origin);
  const isApiRequest = requestUrl.origin === window.location.origin || (API_URL && requestUrl.origin === API_URL);
  if (isApiRequest) {
    try {
      const auth = JSON.parse(localStorage.getItem(roleAuthKey(role)) || 'null');
      if (auth?.accessToken) headers.set('Authorization', `Bearer ${auth.accessToken}`);
    } catch {
      // Ignore malformed local auth state; the server will reject protected requests.
    }
  }
  return fetch(requestUrl, { ...options, headers }).then((response) => {
    if (response.status === 401 && path !== '/api/v1/auth/login') {
      clearRoleAuth(role);
      if (window.location.pathname.startsWith('/doctor')) {
        window.location.assign('/doctor/login');
      } else if (window.location.pathname.startsWith('/laboratory')) {
        window.location.assign('/laboratory/login');
      } else if (window.location.pathname.startsWith('/radiology')) {
        window.location.assign('/radiology/login');
      } else if (window.location.pathname.startsWith('/receptionist')) {
        window.location.assign('/receptionist/login');
      }
    }
    return response;
  });
}

export { roleApiFetch, apiUrl, clearRoleAuth, roleAuthKey, AUTH_STORAGE_KEYS };
