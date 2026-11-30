const configuredTimeout = Number(import.meta.env.VITE_API_TIMEOUT_MS ?? 30000);

export const environment = {
  apiBaseUrl: (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/+$/, ''),
  apiTimeoutMs:
    Number.isFinite(configuredTimeout) && configuredTimeout > 0 ? configuredTimeout : 30000,
  useCredentials: import.meta.env.VITE_API_USE_CREDENTIALS === 'true',
};
