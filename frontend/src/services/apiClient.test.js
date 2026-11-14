import { vi, it, expect, describe, afterEach, beforeEach } from 'vitest';

import { apiFetch, superAdminSession, clearSuperAdminAuth } from './apiClient';

function createStorage() {
  const values = new Map();
  return {
    clear: () => values.clear(),
    getItem: (key) => values.get(key) ?? null,
    removeItem: (key) => values.delete(key),
    setItem: (key, value) => values.set(key, String(value)),
  };
}

describe('SUPER_ADMIN auth cleanup', () => {
  let storage;

  beforeEach(() => {
    storage = createStorage();
    vi.stubGlobal('localStorage', storage);
    vi.stubGlobal('window', {
      location: { origin: 'http://localhost', host: 'localhost', hostname: 'localhost', pathname: '/super-admin', assign: vi.fn() },
      localStorage: storage,
    });
  });
  afterEach(() => {
    storage.clear();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('clears stale auth and redirects on a protected 401', async () => {
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'stale' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 401 })));

    await apiFetch('/api/v1/super-admin/profile');

    expect(storage.getItem('hms-super-admin-auth')).toBeNull();
    expect(window.location.assign).toHaveBeenCalledWith('/super-admin/login');
  });

  it('does not clear auth for a successful protected request', async () => {
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'valid' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 200 })));

    await apiFetch('/api/v1/super-admin/profile');

    expect(storage.getItem('hms-super-admin-auth')).not.toBeNull();
    expect(fetch.mock.calls[0][0].origin).toBe('http://localhost');
  });

  it('uses the Hospital Owner session rather than a Super Admin token on owner routes', async () => {
    window.location.host = 'citycare.localhost:5173';
    window.location.hostname = 'citycare.localhost';
    window.location.origin = 'http://citycare.localhost:5173';
    window.location.pathname = '/hospital-owner/organization';
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'super-admin-token' }));
    storage.setItem('hms-hospital-owner-auth', JSON.stringify({ accessToken: 'owner-token' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 200 })));

    await apiFetch('/api/v1/owner/organization');

    expect(fetch).toHaveBeenCalledWith(
      expect.any(URL),
      expect.objectContaining({ headers: expect.objectContaining({ get: expect.any(Function) }) })
    );
    expect(fetch.mock.calls[0][1].headers.get('Authorization')).toBe('Bearer owner-token');
  });

  it('uses the Hospital Admin session rather than a Super Admin token on admin routes', async () => {
    window.location.host = 'citycare.localhost:5173';
    window.location.hostname = 'citycare.localhost';
    window.location.origin = 'http://citycare.localhost:5173';
    window.location.pathname = '/hospital-admin/staff';
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'super-admin-token' }));
    storage.setItem('hms-hospital-admin-auth', JSON.stringify({ accessToken: 'admin-token' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 200 })));

    await apiFetch('/api/v1/staff');

    expect(fetch.mock.calls[0][1].headers.get('Authorization')).toBe('Bearer admin-token');
  });

  it('uses the selected clinical role session and current tenant origin', async () => {
    window.location.host = 'citycare.localhost:5173';
    window.location.hostname = 'citycare.localhost';
    window.location.origin = 'http://citycare.localhost:5173';
    window.location.pathname = '/doctor/appointments';
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'platform-token' }));
    storage.setItem('hms-doctor-auth', JSON.stringify({ accessToken: 'doctor-token' }));
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await apiFetch('/api/v1/appointments');

    expect(fetchMock.mock.calls[0][0].origin).toBe('http://citycare.localhost:5173');
    expect(fetchMock.mock.calls[0][1].headers.get('Authorization')).toBe('Bearer doctor-token');
  });

  it('logout cleanup is idempotent', () => {
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'token' }));
    clearSuperAdminAuth();
    clearSuperAdminAuth();
    expect(storage.getItem('hms-super-admin-auth')).toBeNull();
  });

  it('revokes the server session before clearing local auth', async () => {
    storage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'token', refreshToken: 'refresh' }));
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 204 })));

    await superAdminSession.logout();

    expect(fetch).toHaveBeenCalledWith(
      expect.any(URL),
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ refreshToken: 'refresh' }),
        headers: expect.objectContaining({ get: expect.any(Function) }),
      })
    );
    expect(fetch.mock.calls[0][1].headers.get('Authorization')).toBe('Bearer token');
    expect(storage.getItem('hms-super-admin-auth')).toBeNull();
  });
});
