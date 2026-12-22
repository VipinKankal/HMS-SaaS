import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import { getTenantContext, clearTenantContextCache } from './tenantContext';

describe('tenant context request cache', () => {
  beforeEach(() => {
    clearTenantContextCache();
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: { valid: true } }),
    }));
  });

  afterEach(() => {
    clearTenantContextCache();
    vi.unstubAllGlobals();
  });

  it('shares an in-flight request per host and resets the cache when the host changes', async () => {
    const firstHostRequest = getTenantContext('citycare.localhost');
    expect(getTenantContext('citycare.localhost')).toBe(firstHostRequest);
    expect(fetch).toHaveBeenCalledTimes(1);

    await firstHostRequest;
    await getTenantContext('another-hospital.localhost');
    expect(fetch).toHaveBeenCalledTimes(2);
    await getTenantContext('citycare.localhost');
    expect(fetch).toHaveBeenCalledTimes(3);
  });
});
