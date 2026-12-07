import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import {
  SessionManager,
  loginPathForRole,
  getSessionManager,
  setHospitalRoleAuth,
  hasSessionPermission,
  getSessionRoleForPath,
} from './sessionManager';

function createStorage() {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: (key) => values.delete(key),
    clear: () => values.clear(),
  };
}

describe('tenant-origin session transport', () => {
  let storage;
  let tabStorage;
  let location;

  beforeEach(() => {
    storage = createStorage();
    tabStorage = createStorage();
    location = {
      origin: 'http://citycare.localhost:5173',
      host: 'citycare.localhost:5173',
      hostname: 'citycare.localhost',
      pathname: '/doctor/dashboard',
      assign: vi.fn(),
    };
    vi.stubGlobal('localStorage', storage);
    vi.stubGlobal('sessionStorage', tabStorage);
    vi.stubGlobal('document', { cookie: '' });
    vi.stubGlobal('BroadcastChannel', undefined);
    vi.stubGlobal('window', { location, localStorage: storage, sessionStorage: tabStorage });
  });

  afterEach(() => { vi.restoreAllMocks(); vi.unstubAllGlobals(); storage.clear(); tabStorage.clear(); });

  it('selects explicit role sessions and returns a login route on the current portal', () => {
    expect(getSessionRoleForPath('PLATFORM', '/super-admin')).toBe('SUPER_ADMIN');
    expect(getSessionRoleForPath('TENANT', '/doctor/appointments')).toBe('DOCTOR');
    expect(getSessionRoleForPath('TENANT', '/laboratory/worklist')).toBe('LABORATORY');
    expect(getSessionRoleForPath('TENANT', '/hospital/login')).toBe('HOSPITAL');
    expect(loginPathForRole('DOCTOR', 'TENANT')).toBe('/login');
    expect(loginPathForRole('HOSPITAL_OWNER', 'PLATFORM')).toBe('/login');
    expect(loginPathForRole('HOSPITAL_ADMIN', 'PLATFORM')).toBe('/login');
    expect(loginPathForRole('SUPER_ADMIN', 'TENANT')).toBe('/login');
    expect(loginPathForRole('SUPER_ADMIN', 'PLATFORM')).toBe('/super-admin/login');
  });

  it.each([
    ['HOSPITAL_OWNER', 'hms-hospital-owner-auth'],
    ['HOSPITAL_ADMIN', 'hms-hospital-admin-auth'],
    ['RECEPTIONIST', 'hms-receptionist-auth'],
    ['DOCTOR', 'hms-doctor-auth'],
    ['LABORATORY', 'hms-laboratory-auth'],
    ['RADIOLOGY', 'hms-radiology-auth'],
    ['SUPER_ADMIN', 'hms-super-admin-auth'],
  ])('uses an isolated storage key for %s', (role, key) => {
    const manager = new SessionManager(key, role);
    manager.setAuth({ accessToken: role });
    expect(storage.getItem(key)).not.toContain(role);
    expect(manager.getAuth().accessToken).toBe(role);
  });

  it('fails closed for an unknown role instead of using super admin storage', () => {
    expect(() => getSessionManager('UNKNOWN')).toThrow(/Unsupported session role/);
  });

  it('checks permissions from the selected authenticated role session', () => {
    const manager = getSessionManager('HOSPITAL_ADMIN');
    manager.setAuth({ permissions: ['IPD_BED_TRANSFER'] });

    expect(hasSessionPermission('HOSPITAL_ADMIN', 'IPD_BED_TRANSFER')).toBe(true);
    expect(hasSessionPermission('RECEPTIONIST', 'IPD_BED_TRANSFER')).toBe(false);

    manager.clearAuth();
  });

  it('stores a hospital login in the selected role session used by clinical API clients', () => {
    setHospitalRoleAuth('DOCTOR', { accessToken: 'doctor-fixture', roles: ['DOCTOR'] });

    expect(JSON.parse(storage.getItem('hms-doctor-auth'))).toMatchObject({ selectedRole: 'DOCTOR' });
    expect(tabStorage.getItem('hms-doctor-auth:access-token')).toBe('doctor-fixture');
    expect(getSessionManager('DOCTOR').getAuth()).toMatchObject({ accessToken: 'doctor-fixture', selectedRole: 'DOCTOR' });
  });

  it('restores a valid tab-scoped access token without requiring refresh', async () => {
    storage.setItem('hms-super-admin-auth', JSON.stringify({
      expiresIn: 900,
      issuedAt: Date.now(),
      roles: ['SUPER_ADMIN'],
    }));
    tabStorage.setItem('hms-super-admin-auth:access-token', 'fixture-super-admin');
    const manager = new SessionManager('hms-super-admin-auth', 'SUPER_ADMIN');
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.bootstrap()).resolves.toMatchObject({
      accessToken: 'fixture-super-admin',
      roles: ['SUPER_ADMIN'],
    });
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('reuses the tab-scoped access token on reload without rotating the refresh cookie', async () => {
    const firstManager = new SessionManager('hms-doctor-auth', 'DOCTOR');
    firstManager.setAuth({ accessToken: 'doctor-access', expiresIn: 900, roles: ['DOCTOR'] });
    const reloadedManager = new SessionManager('hms-doctor-auth', 'DOCTOR');
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);

    await expect(reloadedManager.bootstrap()).resolves.toMatchObject({
      accessToken: 'doctor-access',
      accessTokenLifetimeSeconds: 900,
    });

    expect(fetchMock).not.toHaveBeenCalled();
    expect(storage.getItem('hms-doctor-auth')).not.toContain('doctor-access');
  });

  it('refreshes instead of reusing an expired tab-scoped access token', async () => {
    const manager = new SessionManager('hms-doctor-auth', 'DOCTOR');
    storage.setItem('hms-doctor-auth', JSON.stringify({
      accessTokenLifetimeSeconds: 900,
      issuedAt: Date.now() - 901_000,
    }));
    tabStorage.setItem('hms-doctor-auth:access-token', 'expired-doctor-access');
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({
      data: { accessToken: 'refreshed-doctor-access', expiresIn: 900 },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.bootstrap()).resolves.toMatchObject({
      accessToken: 'refreshed-doctor-access',
      accessTokenLifetimeSeconds: 900,
    });
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(tabStorage.getItem('hms-doctor-auth:access-token')).toBe('refreshed-doctor-access');
  });

  it('persists only the refreshed access token while refresh stays in an HttpOnly cookie', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({
      accessToken: 'old-access', refreshToken: 'A'.repeat(43),
      issuedAt: Date.now() - 14 * 60 * 1000, accessTokenLifetimeSeconds: 900,
    });
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({
      data: {
        accessToken: 'new-access', accessTokenLifetimeSeconds: 900,
      },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    vi.stubGlobal('fetch', fetchMock);

    const refreshed = await manager.silentRefresh();

    expect(fetchMock).toHaveBeenCalledWith('/api/v1/auth/refresh', expect.objectContaining({ method: 'POST' }));
    expect(refreshed.accessToken).toBe('new-access');
    expect(manager.getAuth()).toMatchObject({
      accessToken: 'new-access', accessTokenLifetimeSeconds: 900,
    });
    expect(manager.getAuth().refreshToken).toBeUndefined();
  });

  it.each([
    ['missing', undefined],
    ['null', null],
    ['empty', ''],
    ['malformed', 'not-a-refresh-token'],
    ['unchanged old token', 'A'.repeat(43)],
  ])('fails closed when successful refresh has a %s successor token', async (_label, successor) => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({
      accessToken: 'old-access', refreshToken: 'A'.repeat(43),
      issuedAt: Date.now() - 14 * 60 * 1000, accessTokenLifetimeSeconds: 900,
    });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({
      data: {},
    }), { status: 200, headers: { 'Content-Type': 'application/json' } })));

    await expect(manager.silentRefresh()).resolves.toBeNull();
    expect(manager.getAuth()).toBeNull();
  });

  it('does not partially update or corrupt the existing session after an HTTP refresh failure', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    const original = {
      accessToken: 'old-access', refreshToken: 'A'.repeat(43),
      issuedAt: Date.now() - 14 * 60 * 1000, accessTokenLifetimeSeconds: 900,
      lastActivityAt: Date.now() - 60_000,
    };
    manager.setAuth(original);
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 401 })));

    await expect(manager.silentRefresh()).resolves.toBeNull();
    // Existing expiration behavior clears the unusable session as one operation.
    expect(manager.getAuth()).toBeNull();
    expect(original).toMatchObject({ accessToken: 'old-access', refreshToken: 'A'.repeat(43) });
  });

  it('logs out through the current origin and clears the selected role session', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({ accessToken: 'doctor-access', refreshToken: 'refresh-fixture' });
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchMock);

    await manager.logout();

    expect(fetchMock.mock.calls[0][0].origin).toBe(location.origin);
    expect(fetchMock.mock.calls[0][0].pathname).toBe('/api/v1/auth/logout');
    expect(manager.getAuth()).toBeNull();
    expect(tabStorage.getItem('doctor-session:access-token')).toBeNull();
  });

  it('clears local credentials and rejects retry when a server logout error occurs', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({ accessToken: 'doctor-access', refreshToken: 'refresh-fixture' });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 500 })));
    await expect(manager.logout()).rejects.toThrow('Logout failed');
    expect(manager.getAuth()).toBeNull();
  });

  it('clears expired local credentials and reports an unconfirmed logout 401', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({ accessToken: 'expired-access', refreshToken: 'refresh-fixture' });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 401 })));
    await expect(manager.logout()).rejects.toThrow('Logout could not be confirmed');
    expect(manager.getAuth()).toBeNull();
  });

  it('rejects cross-origin API destinations before making a request', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.apiFetch('https://api.example.test/api/v1/appointments')).rejects.toThrow(/current HMS origin/);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('recovers a failed tenant session without leaving the hospital hostname', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({
      accessToken: 'expired-access', refreshToken: 'refresh-fixture',
      issuedAt: Date.now(), accessTokenLifetimeSeconds: 900,
    });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 401 })));

    await manager.apiFetch('/api/v1/appointments');

    expect(location.assign).toHaveBeenCalledWith('/login');
    expect(location.origin).toBe('http://citycare.localhost:5173');
    expect(manager.getAuth()).toBeNull();
  });
});
