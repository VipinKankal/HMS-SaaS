import axios from 'axios';
import { normalizeApiError } from '../shared/utils/apiError';
import { getRuntimeConfig } from '../shared/utils/config';
import {
  clearSession,
  getAccessToken,
  getRefreshToken,
  updateSessionTokens,
} from '../auth/session';

const runtimeConfig = getRuntimeConfig();

export function createRequestId() {
  const webCrypto = globalThis.crypto;
  if (typeof webCrypto?.randomUUID === 'function') return webCrypto.randomUUID();
  if (typeof webCrypto?.getRandomValues !== 'function') {
    throw new Error('Secure Web Crypto is required to create request IDs.');
  }

  // RFC 4122 UUID v4. getRandomValues remains available where randomUUID is not,
  // including local HTTP development hosts such as *.lvh.me.
  const bytes = webCrypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

export const apiClient = axios.create({
  baseURL: runtimeConfig.apiBaseUrl,
  timeout: runtimeConfig.requestTimeoutMs,
  withCredentials: false,
  headers: { Accept: 'application/json' },
});

const refreshClient = axios.create({
  baseURL: runtimeConfig.apiBaseUrl,
  timeout: runtimeConfig.requestTimeoutMs,
  withCredentials: false,
  headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
});

let refreshPromise = null;

async function refreshAccessToken() {
  const refreshToken = getRefreshToken();
  if (!refreshToken) throw new Error('No refresh token is available.');

  if (!refreshPromise) {
    refreshPromise = refreshClient
      .post('/auth/refresh', { refreshToken })
      .then((response) => response.data?.data)
      .then((auth) => {
        updateSessionTokens(auth);
        return auth.accessToken;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }

  return refreshPromise;
}

apiClient.interceptors.request.use((request) => {
  const accessToken = getAccessToken();
  request.headers = request.headers || {};
  request.headers['X-Request-Id'] = request.headers['X-Request-Id'] || createRequestId();
  if (accessToken && !request.skipAuthorization) {
    request.headers.Authorization = `Bearer ${accessToken}`;
  }
  return request;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const request = error.config;
    const isUnauthorized = error.response?.status === 401;
    const canRefresh =
      isUnauthorized &&
      request &&
      !request.skipAuthRefresh &&
      !request._retriedAfterRefresh &&
      Boolean(getRefreshToken());

    if (canRefresh) {
      request._retriedAfterRefresh = true;
      try {
        const accessToken = await refreshAccessToken();
        request.headers = request.headers || {};
        request.headers.Authorization = `Bearer ${accessToken}`;
        return apiClient(request);
      } catch {
        clearSession('expired');
      }
    }

    return Promise.reject(normalizeApiError(error));
  },
);

export function unwrapApiResponse(response) {
  if (!response?.data || response.data.success !== true || !('data' in response.data)) {
    throw new Error('The service returned an unexpected response format.');
  }
  return response.data.data;
}
