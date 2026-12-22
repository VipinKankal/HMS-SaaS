const TENANT_CONTEXT_TTL_MS = 1000;
const tenantContextRequests = new Map();
let activeTenantContextHost = null;

function getTenantContext(hostname = window.location.hostname) {
  const key = hostname.toLowerCase();
  if (activeTenantContextHost !== key) {
    tenantContextRequests.clear();
    activeTenantContextHost = key;
  }
  const cached = tenantContextRequests.get(key);
  if (cached && cached.expiresAt > Date.now()) return cached.promise;

  const entry = { expiresAt: Infinity, promise: null };
  entry.promise = fetch('/api/v1/auth/tenant-context', { credentials: 'same-origin' })
    .then(async (response) => ({
      ok: response.ok,
      body: await response.json().catch(() => ({})),
    }))
    .then((result) => {
      entry.expiresAt = Date.now() + TENANT_CONTEXT_TTL_MS;
      return result;
    })
    .catch((error) => {
      if (tenantContextRequests.get(key) === entry) tenantContextRequests.delete(key);
      throw error;
    });
  tenantContextRequests.set(key, entry);
  return entry.promise;
}

function clearTenantContextCache() {
  tenantContextRequests.clear();
  activeTenantContextHost = null;
}

export { getTenantContext, clearTenantContextCache };
