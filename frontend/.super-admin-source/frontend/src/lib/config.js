const TEST_DEFAULT_API_BASE_URL = '/api/v1';

function required(name, value) {
  if (!value || !value.trim()) {
    throw new Error(`Missing required frontend configuration: ${name}`);
  }
  return value.trim();
}

function parseAllowedOrigins(value) {
  return (value || '')
    .split(',')
    .map((origin) => origin.trim())
    .filter(Boolean);
}

export function getRuntimeConfig(env = import.meta.env, location = window.location) {
  const suppliedBaseUrl = env.VITE_API_BASE_URL;
  const baseUrl =
    suppliedBaseUrl || (env.MODE === 'test' ? TEST_DEFAULT_API_BASE_URL : undefined);
  const configuredBaseUrl = required('VITE_API_BASE_URL', baseUrl);
  const resolvedUrl = new URL(configuredBaseUrl, location.origin);

  if (!['http:', 'https:'].includes(resolvedUrl.protocol)) {
    throw new Error('VITE_API_BASE_URL must use HTTP(S) or be a same-origin path.');
  }

  if (resolvedUrl.origin !== location.origin) {
    const allowedOrigins = parseAllowedOrigins(env.VITE_API_ALLOWED_ORIGINS);
    if (!allowedOrigins.includes(resolvedUrl.origin)) {
      throw new Error(
        'Cross-origin API URLs must be explicitly listed in VITE_API_ALLOWED_ORIGINS.',
      );
    }
  }

  const normalizedBaseUrl = configuredBaseUrl.replace(/\/+$/, '');
  if (!normalizedBaseUrl) {
    throw new Error('VITE_API_BASE_URL cannot resolve to an empty path.');
  }

  return Object.freeze({
    apiBaseUrl: normalizedBaseUrl,
    apiOrigin: resolvedUrl.origin,
    requestTimeoutMs: 15_000,
  });
}
