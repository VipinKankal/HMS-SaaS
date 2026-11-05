import { afterEach, describe, expect, it, vi } from 'vitest';

import { apiFetch, clearSuperAdminAuth } from './apiClient';

describe('SUPER_ADMIN auth cleanup', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    localStorage.clear();
    window.history.replaceState({}, '', '/super-admin');
  });

  it('clears stale auth and redirects on a protected 401', async () => {
    localStorage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'stale' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 401 })));

    await apiFetch('/api/v1/super-admin/profile');

    expect(localStorage.getItem('hms-super-admin-auth')).toBeNull();
    expect(window.location.pathname).toBe('/super-admin/login');
  });

  it('does not clear auth for a successful protected request', async () => {
    localStorage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'valid' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 200 })));

    await apiFetch('/api/v1/super-admin/profile');

    expect(localStorage.getItem('hms-super-admin-auth')).not.toBeNull();
  });

  it('logout cleanup is idempotent', () => {
    localStorage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'token' }));
    clearSuperAdminAuth();
    clearSuperAdminAuth();
    expect(localStorage.getItem('hms-super-admin-auth')).toBeNull();
  });
});
