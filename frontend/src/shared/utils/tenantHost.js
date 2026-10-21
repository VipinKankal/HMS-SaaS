export function getCurrentHostname() {
  return typeof window !== 'undefined' ? window.location.hostname : '';
}

export function ownsCurrentTenant(organization, hostname = getCurrentHostname()) {
  const slug = organization?.slug?.trim()?.toLowerCase();
  const baseDomain = (import.meta.env.VITE_TENANT_BASE_DOMAIN || 'lvh.me').toLowerCase();
  return Boolean(slug) && hostname.toLowerCase() === `${slug}.${baseDomain}`;
}
