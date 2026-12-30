const DEFAULT_RESERVED_LABELS = ['admin', 'api', 'www'];
const TENANT_LABEL = /^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$/;

export function getHostnameConfiguration(env = import.meta.env || {}) {
  const local = env.DEV === true || env.MODE === 'development';
  return {
    platformHost: (env.VITE_PLATFORM_HOST || (local ? 'localhost' : 'hms.com')).toLowerCase(),
    tenantBaseDomain: (env.VITE_TENANT_BASE_DOMAIN || (local ? 'localhost' : 'hms.com')).toLowerCase(),
    reservedLabels: (env.VITE_TENANT_RESERVED_LABELS || DEFAULT_RESERVED_LABELS.join(','))
      .split(',')
      .map((label) => label.trim().toLowerCase())
      .filter((label) => TENANT_LABEL.test(label)),
  };
}

function normalizeHost(input) {
  if (typeof input !== 'string' || !input.trim() || /[,/\\?#@\s[\]]/.test(input)) return null;
  let host = input.trim().toLowerCase();
  const colon = host.lastIndexOf(':');
  if (colon >= 0) {
    const port = host.slice(colon + 1);
    if (!/^\d{1,5}$/.test(port) || Number(port) < 1 || Number(port) > 65535) return null;
    host = host.slice(0, colon);
  }
  if (host.length > 253 || host.startsWith('.') || host.endsWith('.') || host.includes('..')) return null;
  if (!host.split('.').every((label) => TENANT_LABEL.test(label))) return null;
  return host;
}

export function resolveHostname(input, options = getHostnameConfiguration()) {
  const hostname = normalizeHost(input);
  if (!hostname) return { type: 'UNKNOWN', hostname: null, slug: null };

  const platformHost = normalizeHost(options.platformHost);
  const baseDomain = normalizeHost(options.tenantBaseDomain);
  if (!platformHost || !baseDomain) return { type: 'UNKNOWN', hostname, slug: null };
  if (hostname === platformHost) return { type: 'PLATFORM', hostname, slug: null };

  const suffix = `.${baseDomain}`;
  if (!hostname.endsWith(suffix)) return { type: 'UNKNOWN', hostname, slug: null };
  const slug = hostname.slice(0, -suffix.length);
  if (!TENANT_LABEL.test(slug)) return { type: 'UNKNOWN', hostname, slug: null };
  if ((options.reservedLabels || DEFAULT_RESERVED_LABELS).includes(slug)) return { type: 'RESERVED', hostname, slug };
  return { type: 'TENANT', hostname, slug };
}

export function isPathAllowedForHost(type, pathname) {
  const path = pathname || '/';
  const under = (prefix) => path === prefix || path.startsWith(`${prefix}/`);
  const platformRoutes = ['/super-admin', '/', '/user', '/products', '/blog', '/pdf-template', '/lab-report-pdf', '/patient-profile','/ipd-admission','/ipd-discharge','/ipd-transfer','/verify-email-change', '/reset-password', '/404'];
  const tenantRoutes = [
    '/hospital-owner', '/hospital-admin', '/hospital', '/doctor', '/receptionist',
    '/laboratory', '/radiology', '/login', '/forgot-password', '/accept-invitation', '/demo-owner-setup',
    '/demo-admin-setup', '/owner/setup-password', '/admin/setup-password', '/verify-email-change', '/404',
  ];

  if (type === 'PLATFORM') return platformRoutes.some(under);
  if (type === 'TENANT') return tenantRoutes.some(under);
  return false;
}

export function getPlatformLoginUrl(location = window.location, config = getHostnameConfiguration()) {
  const local = config.platformHost === 'localhost' || config.platformHost.endsWith('.localhost');
  const port = local && location.port ? `:${location.port}` : '';
  return `${location.protocol}//${config.platformHost}${port}/super-admin/login`;
}
