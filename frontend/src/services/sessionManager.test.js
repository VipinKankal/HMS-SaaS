import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import {
  SessionManager,
  loginPathForRole,
  getSessionManager,
  clearHospitalAuth,
  replaceHospitalAuth,
  setHospitalRoleAuth,
  hasSessionPermission,
  getSessionRoleForPath,
} from './sessionManager';

const SESSION_ID = '6b3f0b5b-1a49-4c54-9f8c-18438e1ec859';

function createStorage() {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: (key) => values.delete(key),
    clear: () => values.clear(),
    key: (index) => [...values.keys()][index] ?? null,
    get length() { return values.size; },
  };
}

function pendingLogoutCount(targetStorage) {
  return [...Array(targetStorage.length).keys()]
    .map((index) => targetStorage.key(index))
    .filter((key) => key?.startsWith('hms-hospital-pending-logout:')).length;
}

describe('tenant-origin session transport', () => {
  let storage;
  let tabStorage;
  let location;
  let windowListeners;

  beforeEach(() => {
    storage = createStorage();
    tabStorage = createStorage();
    windowListeners = {};
    location = {
      origin: 'http://citycare.localhost:5173',
      host: 'citycare.localhost:5173',
      hostname: 'citycare.localhost',
      pathname: '/doctor/dashboard',
      assign: vi.fn(),
      replace: vi.fn(),
    };
    vi.stubGlobal('localStorage', storage);
    vi.stubGlobal('sessionStorage', tabStorage);
    vi.stubGlobal('document', { cookie: '' });
    vi.stubGlobal('BroadcastChannel', undefined);
    vi.stubGlobal('window', {
      location,
      localStorage: storage,
      sessionStorage: tabStorage,
      addEventListener: (type, listener) => {
        windowListeners[type] = [...(windowListeners[type] || []), listener];
      },
    });
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    storage.clear();
    tabStorage.clear();
  });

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

  it('clears stale role sessions when a different hospital role logs in', () => {
    getSessionManager('HOSPITAL_ADMIN').setAuth({ accessToken: 'old-admin', roles: ['HOSPITAL_ADMIN'] });

    setHospitalRoleAuth('RECEPTIONIST', { accessToken: 'new-receptionist', roles: ['RECEPTIONIST'] });

    expect(getSessionManager('HOSPITAL_ADMIN').getAuth()).toBeNull();
    expect(tabStorage.getItem('hms-hospital-admin-auth:access-token')).toBeNull();
    expect(getSessionManager('RECEPTIONIST').getAuth()).toMatchObject({
      accessToken: 'new-receptionist',
      selectedRole: 'RECEPTIONIST',
    });
  });

  it('keeps platform authentication isolated during hospital role replacement', () => {
    getSessionManager('SUPER_ADMIN').setAuth({ accessToken: 'platform-session' });
    getSessionManager('HOSPITAL_ADMIN').setAuth({ accessToken: 'old-hospital-session' });

    setHospitalRoleAuth('DOCTOR', { accessToken: 'new-doctor-session' });

    expect(getSessionManager('SUPER_ADMIN').getAuth().accessToken).toBe('platform-session');
    expect(getSessionManager('HOSPITAL_ADMIN').getAuth()).toBeNull();
    expect(getSessionManager('DOCTOR').getAuth().accessToken).toBe('new-doctor-session');
  });

  it('does not restore a refresh response that started before the session was replaced', async () => {
    const manager = new SessionManager('doctor-bootstrap-race', 'DOCTOR');
    let resolveRefresh;
    vi.stubGlobal('fetch', vi.fn(() => new Promise((resolve) => { resolveRefresh = resolve; })));

    const bootstrap = manager.bootstrap();
    manager.clearAuth();
    manager.setAuth({ accessToken: 'new-doctor-session' });
    resolveRefresh(new Response(JSON.stringify({
      data: { accessToken: 'stale-doctor-session', expiresIn: 900 },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));

    await expect(bootstrap).resolves.toBeNull();
    expect(manager.getAuth().accessToken).toBe('new-doctor-session');
  });

  it('ignores global session replacement and only clears the matching hospital session', () => {
    class TestBroadcastChannel {
      static channels = [];
      constructor(name) {
        this.name = name;
        this.listeners = [];
        TestBroadcastChannel.channels.push(this);
      }
      addEventListener(_type, listener) { this.listeners.push(listener); }
      postMessage() {}
      dispatch(data) { this.listeners.forEach((listener) => listener({ data })); }
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    location.pathname = '/receptionist/appointments';
    const admin = new SessionManager('hms-hospital-admin-auth', 'HOSPITAL_ADMIN');
    const receptionist = new SessionManager('hms-receptionist-auth', 'RECEPTIONIST');
    const otherSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    admin.setAuth({ accessToken: 'stale-admin', sessionId: otherSessionId });
    receptionist.setAuth({ accessToken: 'stale-receptionist', sessionId: SESSION_ID });

    TestBroadcastChannel.channels.forEach((channel) => channel.dispatch({
      type: 'SESSION_REPLACED',
      scope: 'HOSPITAL',
      source: 'another-tab',
    }));
    expect(admin.getAuth()).not.toBeNull();
    expect(receptionist.getAuth()).not.toBeNull();

    TestBroadcastChannel.channels.forEach((channel) => channel.dispatch({
      type: 'LOGGED_OUT',
      sessionId: SESSION_ID,
      source: 'another-tab',
    }));

    expect(admin.getAuth()).not.toBeNull();
    expect(receptionist.getAuth()).toBeNull();
    expect(location.replace).toHaveBeenCalledWith('/login');
  });

  it('revokes browser-scoped sessions before completing hospital login replacement', async () => {
    class TestBroadcastChannel {
      static channels = [];
      constructor(name) {
        this.name = name;
        this.listeners = [];
        this.messages = [];
        TestBroadcastChannel.channels.push(this);
      }
      addEventListener(_type, listener) { this.listeners.push(listener); }
      postMessage(message) { this.messages.push(message); }
      dispatch(data) { this.listeners.forEach((listener) => listener({ data })); }
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    clearHospitalAuth();
    const manager = getSessionManager('RECEPTIONIST');
    manager.setAuth({
      accessToken: 'old-access-token',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
    });
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf-value`;
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await replaceHospitalAuth();

    expect(manager.getAuth()).toBeNull();
    expect(fetchMock).toHaveBeenCalledWith(
      new URL(`/api/v1/auth/hospital/session-recovery-v2/${SESSION_ID}/logout`, location.origin),
      expect.objectContaining({
        credentials: 'include',
        headers: expect.objectContaining({ get: expect.any(Function) }),
      }),
    );
    const headers = fetchMock.mock.calls[0][1].headers;
    expect(headers.get('X-HMS-Refresh-Session-Id')).toBe(SESSION_ID);
    expect(headers.has('X-CSRF-Token')).toBe(false);
    expect(headers.has('Authorization')).toBe(false);
    const message = TestBroadcastChannel.channels.flatMap((channel) => channel.messages)
      .find((entry) => entry.type === 'HOSPITAL_LOGIN_REPLACED');
    expect(message).toMatchObject({ type: 'HOSPITAL_LOGIN_REPLACED', scope: 'HOSPITAL' });
    expect(Object.keys(message).sort()).toEqual(['eventId', 'scope', 'source', 'type']);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('revokes every cookie-bound hospital session but excludes the new login session', async () => {
    const newSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=old-csrf`;
    document.cookie += `; hms-hospital-csrf-${newSessionId}=new-csrf`;
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await replaceHospitalAuth(newSessionId);

    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, options] = fetchMock.mock.calls[0];
    expect(url.pathname).toBe(`/api/v1/auth/hospital/session-recovery-v2/${SESSION_ID}/logout`);
    expect(options.headers.get('X-HMS-Refresh-Session-Id')).toBe(SESSION_ID);
    expect(options.headers.has('X-CSRF-Token')).toBe(false);
    expect(options.headers.has('Authorization')).toBe(false);
    expect(options.credentials).toBe('include');
  });

  it('handles old sessions independently, deduplicates IDs, and continues after a rejected proof', async () => {
    const secondSessionId = 'e40d38cb-4bdb-40d1-89b9-7ea0b32e4022';
    const newSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    clearHospitalAuth();
    const platform = getSessionManager('SUPER_ADMIN');
    platform.setAuth({ accessToken: 'platform-session' });
    document.cookie = [
      `hms-hospital-csrf-${SESSION_ID}=old-csrf`,
      `hms-hospital-csrf-${SESSION_ID}=duplicate-csrf`,
      `hms-hospital-csrf-${secondSessionId}=other-csrf`,
      `hms-hospital-csrf-${newSessionId}=new-csrf`,
    ].join('; ');
    const fetchMock = vi.fn((_url, options) => Promise.resolve(new Response('{}', {
      status: options.headers.get('X-HMS-Refresh-Session-Id') === SESSION_ID ? 401 : 200,
    })));
    vi.stubGlobal('fetch', fetchMock);
    const diagnostic = vi.spyOn(console, 'error').mockImplementation(() => {});

    await expect(replaceHospitalAuth(newSessionId)).resolves.toBeUndefined();

    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(new Set(fetchMock.mock.calls.map(([, options]) => (
      options.headers.get('X-HMS-Refresh-Session-Id')
    )))).toEqual(new Set([SESSION_ID, secondSessionId]));
    expect(storage.getItem(`hms-hospital-pending-logout:${SESSION_ID}`)).toBeNull();
    expect(diagnostic).toHaveBeenCalledOnce();
    expect(diagnostic.mock.calls[0]).toEqual([
      'Unable to confirm logout for a previous hospital session.',
      'Logout could not be confirmed. Please sign in again.',
    ]);

    setHospitalRoleAuth('RECEPTIONIST', { accessToken: 'new-hospital-session' });
    expect(getSessionManager('RECEPTIONIST').getAuth().accessToken).toBe('new-hospital-session');
    expect(platform.getAuth().accessToken).toBe('platform-session');
  });

  it('serializes session replacement logout requests', async () => {
    const secondSessionId = 'e40d38cb-4bdb-40d1-89b9-7ea0b32e4022';
    const newSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    clearHospitalAuth();
    document.cookie = [
      `hms-hospital-csrf-${SESSION_ID}=old-csrf`,
      `hms-hospital-csrf-${secondSessionId}=other-csrf`,
    ].join('; ');
    let finishFirstRequest;
    let finishSecondRequest;
    const fetchMock = vi.fn()
      .mockImplementationOnce(() => new Promise((resolve) => { finishFirstRequest = resolve; }))
      .mockImplementationOnce(() => new Promise((resolve) => { finishSecondRequest = resolve; }));
    vi.stubGlobal('fetch', fetchMock);

    const replacement = replaceHospitalAuth(newSessionId);
    await Promise.resolve();
    expect(fetchMock).toHaveBeenCalledTimes(1);

    finishFirstRequest(new Response('{}', { status: 401 }));
    await vi.waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(2));

    finishSecondRequest(new Response('{}', { status: 200 }));
    await replacement;
  });

  it('limits old-session cleanup to ten sessions per batch', async () => {
    clearHospitalAuth();
    vi.useFakeTimers();
    const oldSessionIds = Array.from({ length: 12 }, (_, index) =>
      `00000000-0000-4000-8000-${String(index + 1).padStart(12, '0')}`);
    document.cookie = oldSessionIds
      .map((sessionId) => `hms-hospital-csrf-${sessionId}=csrf`)
      .join('; ');
    const newSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await replaceHospitalAuth(newSessionId);
    expect(fetchMock).toHaveBeenCalledTimes(10);
    expect(pendingLogoutCount(storage)).toBe(2);

    await vi.runOnlyPendingTimersAsync();
    expect(fetchMock).toHaveBeenCalledTimes(12);
    expect(pendingLogoutCount(storage)).toBe(0);
  });

  it('deduplicates the same recovery logout across independent tab managers', async () => {
    const firstTab = await import('./sessionManager.js?tab=first');
    const secondTab = await import('./sessionManager.js?tab=second');
    const newSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    const lockQueues = new Map();
    const requestLock = vi.fn((name, _options, action) => {
      const previous = lockQueues.get(name) || Promise.resolve();
      const current = previous.then(action);
      lockQueues.set(name, current.catch(() => undefined));
      return current;
    });
    vi.stubGlobal('navigator', { locks: { request: requestLock } });
    clearHospitalAuth();
    firstTab.clearHospitalAuth();
    secondTab.clearHospitalAuth();
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf`;
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await Promise.all([
      firstTab.replaceHospitalAuth(newSessionId),
      secondTab.replaceHospitalAuth(newSessionId),
    ]);

    expect(fetchMock).toHaveBeenCalledOnce();
    expect(requestLock).toHaveBeenCalledWith(
      `hms-hospital-session-logout:${SESSION_ID}`,
      expect.objectContaining({ mode: 'exclusive' }),
      expect.any(Function),
    );
  });

  it('cancels a stale cleanup job when a later successful login replaces it', async () => {
    clearHospitalAuth();
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf`;
    let firstSignal;
    const fetchMock = vi.fn()
      .mockImplementationOnce((_url, options) => new Promise((_resolve, reject) => {
        firstSignal = options.signal;
        options.signal.addEventListener('abort', () => reject(options.signal.reason), { once: true });
      }))
      .mockResolvedValueOnce(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    const firstLogin = replaceHospitalAuth('95e91a4e-1b9a-4a80-8b6a-4db425e63eea');
    await vi.waitFor(() => expect(firstSignal).toBeTruthy());
    const secondLogin = replaceHospitalAuth('e40d38cb-4bdb-40d1-89b9-7ea0b32e4022');
    await Promise.all([firstLogin, secondLogin]);

    expect(firstSignal.aborted).toBe(true);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('clears an old tab when the storage fallback reports hospital login replacement', () => {
    location.pathname = '/receptionist/appointments';
    const manager = new SessionManager('hms-receptionist-auth', 'RECEPTIONIST');
    manager.setAuth({ accessToken: 'stale-access', sessionId: SESSION_ID });
    const replacementMessage = {
      type: 'HOSPITAL_LOGIN_REPLACED',
      scope: 'HOSPITAL',
      source: 'other-tab',
      eventId: 'replacement-1',
    };

    windowListeners.storage.forEach((listener) => listener({
      key: 'hms-hospital-session-replacement',
      newValue: JSON.stringify(replacementMessage),
    }));

    expect(manager.getAuth()).toBeNull();
    expect(location.replace).toHaveBeenCalledWith('/login');
  });

  it('clears an old tab session without duplicating replacement logout requests', () => {
    class TestBroadcastChannel {
      constructor() {}
      addEventListener() {}
      postMessage() {}
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    location.pathname = '/receptionist/appointments';
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf-value`;
    const manager = new SessionManager('hms-receptionist-auth', 'RECEPTIONIST');
    manager.setAuth({
      accessToken: 'old-access-token',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
    });
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    manager.handleBroadcastMessage({
      type: 'HOSPITAL_LOGIN_REPLACED',
      scope: 'HOSPITAL',
      source: 'another-tab',
    });

    expect(manager.getAuth()).toBeNull();
    expect(fetchMock).not.toHaveBeenCalled();
    expect(location.replace).toHaveBeenCalledWith('/login');
  });

  it('does not replace SUPER_ADMIN sessions on hospital login in another tab', () => {
    const manager = new SessionManager('hms-super-admin-auth', 'SUPER_ADMIN');
    manager.setAuth({ accessToken: 'platform-access-token' });

    manager.handleBroadcastMessage({
      type: 'HOSPITAL_LOGIN_REPLACED',
      scope: 'HOSPITAL',
      source: 'another-tab',
    });

    expect(manager.getAuth().accessToken).toBe('platform-access-token');
  });

  it('uses backend roles and permissions instead of locally cached role data', async () => {
    const manager = new SessionManager('verification-session', 'RECEPTIONIST');
    manager.setAuth({
      accessToken: 'verified-access',
      roles: ['HOSPITAL_ADMIN'],
      permissions: ['LOCAL_ONLY'],
    });
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: {
        id: 'backend-user',
        roles: ['RECEPTIONIST'],
        permissions: ['RECEPTION_VIEW'],
        features: [],
      },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    vi.stubGlobal('fetch', fetchMock);

    const verified = await manager.verifySession();

    expect(fetchMock).toHaveBeenCalledWith(
      new URL('/api/v1/me', location.origin),
      expect.objectContaining({ headers: expect.objectContaining({ get: expect.any(Function) }) })
    );
    expect(fetchMock.mock.calls[0][1].headers.get('Authorization')).toBe('Bearer verified-access');
    expect(verified).toMatchObject({
      user: { id: 'backend-user' },
      roles: ['RECEPTIONIST'],
      permissions: ['RECEPTION_VIEW'],
    });
  });

  it('shares the current-user request between session verification and profile consumers', async () => {
    const manager = new SessionManager('shared-profile-session', 'RECEPTIONIST');
    manager.setAuth({ accessToken: 'verified-access', sessionId: SESSION_ID });
    let resolveFetch;
    const fetchMock = vi.fn(() => new Promise((resolve) => { resolveFetch = resolve; }));
    vi.stubGlobal('fetch', fetchMock);

    const profileRequest = manager.getCurrentUser();
    const verificationRequest = manager.verifySession();
    expect(fetchMock).toHaveBeenCalledTimes(1);

    resolveFetch(new Response(JSON.stringify({
      success: true,
      data: {
        id: 'backend-user',
        roles: ['RECEPTIONIST'],
        permissions: ['RECEPTION_VIEW'],
        features: [],
      },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));

    const [profile, verified] = await Promise.all([profileRequest, verificationRequest]);
    expect(profile.body.data.id).toBe('backend-user');
    expect(verified.user.id).toBe('backend-user');
    await manager.getCurrentUser();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('rejects a locally cached role that the backend does not grant', async () => {
    const manager = new SessionManager('admin-verification-session', 'HOSPITAL_ADMIN');
    manager.setAuth({ accessToken: 'receptionist-access', roles: ['HOSPITAL_ADMIN'] });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: { id: 'backend-user', roles: ['RECEPTIONIST'], permissions: [], features: [] },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } })));

    await expect(manager.verifySession()).resolves.toBeNull();
    expect(manager.getAuth()).toBeNull();
  });

  it.each([
    ['HOSPITAL_OWNER', 'HOSPITAL_OWNER'],
    ['HOSPITAL_ADMIN', 'HOSPITAL_ADMIN'],
    ['RECEPTIONIST', 'RECEPTIONIST'],
    ['DOCTOR', 'DOCTOR'],
    ['LABORATORY', 'LABORATORY_STAFF'],
    ['RADIOLOGY', 'RADIOLOGY_STAFF'],
  ])('verifies the backend role for %s sessions', async (sessionRole, backendRole) => {
    const manager = new SessionManager(`verify-${sessionRole}`, sessionRole);
    manager.setAuth({ accessToken: 'access-token' });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: { id: 'backend-user', roles: [backendRole], permissions: [], features: [] },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } })));

    await expect(manager.verifySession()).resolves.toMatchObject({
      user: { id: 'backend-user' },
      roles: [backendRole],
    });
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

  it('keeps SUPER_ADMIN refresh on the existing shared-cookie protocol', async () => {
    const manager = new SessionManager('hms-super-admin-auth', 'SUPER_ADMIN');
    manager.setAuth({
      accessToken: 'platform-access',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    document.cookie = 'hms-csrf-token=platform-csrf';
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({
      data: { accessToken: 'new-platform-access', expiresIn: 900 },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.silentRefresh()).resolves.toMatchObject({
      accessToken: 'new-platform-access',
    });

    const request = fetchMock.mock.calls[0][1];
    expect(request.credentials).toBe('include');
    expect(request.headers.get('X-CSRF-Token')).toBe('platform-csrf');
    expect(request.headers.get('X-HMS-Refresh-Protocol')).toBeNull();
    expect(request.headers.get('X-HMS-Refresh-Session-Id')).toBeNull();
  });

  it('preserves the original SUPER_ADMIN session start across access-token refresh', async () => {
    const manager = new SessionManager('hms-super-admin-auth', 'SUPER_ADMIN');
    const sessionStartedAt = Date.now() - 60 * 60 * 1000;
    manager.setAuth({
      accessToken: 'platform-access',
      issuedAt: Date.now() - 14 * 60 * 1000,
      sessionStartedAt,
      accessTokenLifetimeSeconds: 900,
    });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({
      data: { accessToken: 'new-platform-access', expiresIn: 900 },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } })));

    await manager.silentRefresh();

    expect(manager.getAuth().sessionStartedAt).toBe(sessionStartedAt);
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
    }), {
      status: 200,
      headers: { 'Content-Type': 'application/json', 'X-HMS-Refresh-Session-Id': SESSION_ID },
    }));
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
    }), {
      status: 200,
      headers: { 'Content-Type': 'application/json', 'X-HMS-Refresh-Session-Id': SESSION_ID },
    }));
    vi.stubGlobal('fetch', fetchMock);

    const refreshed = await manager.silentRefresh();

    expect(fetchMock).toHaveBeenCalledWith('/api/v1/auth/refresh', expect.objectContaining({ method: 'POST' }));
    expect(refreshed.accessToken).toBe('new-access');
    expect(manager.getAuth()).toMatchObject({
      accessToken: 'new-access', accessTokenLifetimeSeconds: 900,
    });
    expect(manager.getAuth().refreshToken).toBeUndefined();
  });

  it('uses a peer success that arrives before the stale refresh response', async () => {
    class TestBroadcastChannel {
      static channels = [];
      constructor() {
        this.listeners = [];
        this.messages = [];
        TestBroadcastChannel.channels.push(this);
      }
      addEventListener(_type, listener) { this.listeners.push(listener); }
      postMessage(message) { this.messages.push(message); }
      dispatch(data) { this.listeners.forEach((listener) => listener({ data })); }
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf-value`;
    const manager = new SessionManager('doctor-concurrent-refresh', 'DOCTOR');
    manager.setAuth({
      accessToken: 'stale-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    const channel = TestBroadcastChannel.channels[0];
    let resolveRefresh;
    let resolveRecovery;
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/auth/refresh')) {
        return new Promise((resolve) => { resolveRefresh = resolve; });
      }
      return new Promise((resolve) => { resolveRecovery = resolve; });
    });
    vi.stubGlobal('fetch', fetchMock);

    const refresh = manager.silentRefresh();
    channel.dispatch({
      type: 'REFRESH_SUCCEEDED',
      sessionId: SESSION_ID,
      operationId: 'peer-operation',
      source: 'peer-tab',
    });
    resolveRecovery(new Response(JSON.stringify({
      data: { accessToken: 'recovered-access', expiresIn: 900 },
    }), {
      status: 200,
      headers: { 'X-HMS-Refresh-Session-Id': SESSION_ID },
    }));
    await manager.peerRecoveryPromises.get(SESSION_ID).promise;
    resolveRefresh(new Response(JSON.stringify({
      success: false,
      error: { code: 'AUTH_REFRESH_TOKEN_STALE' },
    }), { status: 401 }));

    await expect(refresh).resolves.toMatchObject({
      accessToken: 'recovered-access',
      sessionId: SESSION_ID,
    });

    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[0][1].headers.get('X-HMS-Refresh-Protocol')).toBe('session-v2');
    expect(fetchMock.mock.calls[0][1].headers.get('X-HMS-Refresh-Session-Id')).toBe(SESSION_ID);
    expect(fetchMock.mock.calls[1][1].headers.get('Authorization')).toBeNull();
    expect(fetchMock.mock.calls[1][1].credentials).toBe('include');
    expect(fetchMock.mock.calls[1][1].body).toBeUndefined();
    expect(fetchMock.mock.calls[1][1].headers.get('X-CSRF-Token')).toBe('csrf-value');
    expect(channel.messages).toHaveLength(1);
    for (const message of channel.messages) {
      expect(Object.keys(message).sort()).toEqual(['operationId', 'sessionId', 'source', 'status', 'type']);
      expect(message).not.toHaveProperty('accessToken');
      expect(message).not.toHaveProperty('refreshToken');
      expect(message).not.toHaveProperty('csrfToken');
    }
  });

  it('preserves a peer-refreshed session when access-only recovery is unavailable', async () => {
    class TestBroadcastChannel {
      static channels = [];
      constructor() {
        this.listeners = [];
        TestBroadcastChannel.channels.push(this);
      }
      addEventListener(_type, listener) { this.listeners.push(listener); }
      postMessage() {}
      dispatch(data) { this.listeners.forEach((listener) => listener({ data })); }
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    const manager = new SessionManager('doctor-peer-recovery-failure', 'DOCTOR');
    manager.setAuth({
      accessToken: 'stale-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    let resolveRefresh;
    let resolveRecovery;
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/auth/refresh')) {
        return new Promise((resolve) => { resolveRefresh = resolve; });
      }
      return new Promise((resolve) => { resolveRecovery = resolve; });
    });
    vi.stubGlobal('fetch', fetchMock);

    const refresh = manager.silentRefresh();
    TestBroadcastChannel.channels[0].dispatch({
      type: 'REFRESH_SUCCEEDED',
      sessionId: SESSION_ID,
      operationId: 'peer-operation',
      source: 'peer-tab',
    });
    resolveRefresh(new Response(JSON.stringify({
      error: { code: 'AUTH_REFRESH_TOKEN_STALE' },
    }), { status: 401 }));
    resolveRecovery(new Response(null, { status: 503 }));

    await expect(refresh).resolves.toMatchObject({ accessToken: 'stale-access' });
    expect(manager.getAuth()).toMatchObject({ accessToken: 'stale-access', sessionId: SESSION_ID });
    expect(manager.peerRefreshSuccesses.has(SESSION_ID)).toBe(true);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('does not clear or replay an API request after recovery failed for a peer-refreshed session', async () => {
    class TestBroadcastChannel {
      static channels = [];
      constructor() {
        this.listeners = [];
        TestBroadcastChannel.channels.push(this);
      }
      addEventListener(_type, listener) { this.listeners.push(listener); }
      postMessage() {}
      dispatch(data) { this.listeners.forEach((listener) => listener({ data })); }
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    const manager = new SessionManager('doctor-peer-api-race', 'DOCTOR');
    manager.setAuth({
      accessToken: 'stale-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    let resolveRefresh;
    let resolveRecovery;
    let refreshCount = 0;
    let recoveryCount = 0;
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/appointments')) {
        return Promise.resolve(new Response(null, { status: 401 }));
      }
      if (String(url).includes('/auth/refresh')) {
        refreshCount += 1;
        if (refreshCount > 1) {
          return Promise.resolve(new Response(JSON.stringify({
            error: { code: 'AUTH_REFRESH_TOKEN_STALE' },
          }), { status: 401 }));
        }
        return new Promise((resolve) => { resolveRefresh = resolve; });
      }
      recoveryCount += 1;
      if (recoveryCount > 1) return Promise.resolve(new Response(null, { status: 503 }));
      return new Promise((resolve) => { resolveRecovery = resolve; });
    });
    vi.stubGlobal('fetch', fetchMock);

    const request = manager.apiFetch('/api/v1/appointments');
    await Promise.resolve();
    TestBroadcastChannel.channels[0].dispatch({
      type: 'REFRESH_SUCCEEDED',
      sessionId: SESSION_ID,
      operationId: 'peer-operation',
      source: 'peer-tab',
    });
    resolveRefresh(new Response(JSON.stringify({
      error: { code: 'AUTH_REFRESH_TOKEN_STALE' },
    }), { status: 401 }));
    resolveRecovery(new Response(null, { status: 503 }));

    await expect(request).resolves.toMatchObject({ status: 401 });
    expect(manager.getAuth()).toMatchObject({ accessToken: 'stale-access', sessionId: SESSION_ID });
    await expect(manager.apiFetch('/api/v1/appointments')).resolves.toMatchObject({ status: 401 });
    expect(manager.getAuth()).toMatchObject({ accessToken: 'stale-access', sessionId: SESSION_ID });
    expect(fetchMock.mock.calls.filter(([url]) => String(url).includes('/appointments'))).toHaveLength(2);
    expect(fetchMock.mock.calls.filter(([url]) => String(url).includes('/auth/refresh'))).toHaveLength(2);
    expect(fetchMock.mock.calls.filter(([url]) => String(url).includes('/session-access'))).toHaveLength(2);
  });

  it('clears only the matching session when access-only recovery confirms expiry', async () => {
    class TestBroadcastChannel {
      static channels = [];
      constructor() {
        this.listeners = [];
        TestBroadcastChannel.channels.push(this);
      }
      addEventListener(_type, listener) { this.listeners.push(listener); }
      postMessage() {}
      dispatch(data) { this.listeners.forEach((listener) => listener({ data })); }
    }
    vi.stubGlobal('BroadcastChannel', TestBroadcastChannel);
    const admin = new SessionManager('hms-hospital-admin-auth', 'HOSPITAL_ADMIN');
    const receptionist = new SessionManager('hms-receptionist-auth', 'RECEPTIONIST');
    const otherSessionId = '95e91a4e-1b9a-4a80-8b6a-4db425e63eea';
    admin.setAuth({ accessToken: 'admin-access', sessionId: SESSION_ID, sessionProtocol: 'session-v2' });
    receptionist.setAuth({
      accessToken: 'receptionist-access',
      sessionId: otherSessionId,
      sessionProtocol: 'session-v2',
    });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 401 })));

    TestBroadcastChannel.channels.forEach((channel) => channel.dispatch({
      type: 'REFRESH_SUCCEEDED',
      sessionId: SESSION_ID,
      operationId: 'peer-operation',
      source: 'peer-tab',
    }));
    await admin.peerRecoveryPromises.get(SESSION_ID).promise;

    expect(admin.getAuth()).toBeNull();
    expect(receptionist.getAuth()).toMatchObject({
      accessToken: 'receptionist-access',
      sessionId: otherSessionId,
    });
  });

  it('bounds peer waiting and attempts access-only recovery only once after timeout', async () => {
    const manager = new SessionManager('doctor-peer-timeout', 'DOCTOR');
    manager.setAuth({
      accessToken: 'stale-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    const wait = vi.spyOn(manager, 'waitForPeerRefresh').mockResolvedValue(false);
    const fetchMock = vi.fn((url) => Promise.resolve(String(url).includes('/auth/refresh')
      ? new Response(JSON.stringify({ error: { code: 'AUTH_REFRESH_TOKEN_STALE' } }), { status: 401 })
      : new Response(null, { status: 503 })));
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.silentRefresh()).resolves.toBeNull();

    expect(wait).toHaveBeenCalledTimes(1);
    expect(wait).toHaveBeenCalledWith(SESSION_ID, expect.any(String));
    expect(fetchMock.mock.calls.filter(([url]) => String(url).includes('/auth/refresh'))).toHaveLength(1);
    expect(fetchMock.mock.calls.filter(([url]) => String(url).includes('/session-access'))).toHaveLength(1);
    expect(manager.getAuth()).toBeNull();
  });

  it('resolves peer refresh waiters within the fixed timeout', async () => {
    const manager = new SessionManager('doctor-peer-wait-timeout', 'DOCTOR');
    vi.useFakeTimers();

    const waiting = manager.waitForPeerRefresh(SESSION_ID, 'local-operation');
    await vi.advanceTimersByTimeAsync(2500);

    await expect(waiting).resolves.toBe(false);
    expect(manager.refreshWaiters).toHaveLength(0);
    vi.useRealTimers();
  });

  it('does not migrate a new-protocol session when its session ID is missing', async () => {
    const manager = new SessionManager('doctor-missing-session-id', 'DOCTOR');
    manager.setAuth({
      accessToken: 'new-protocol-access',
      sessionProtocol: 'session-v2',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.silentRefresh()).resolves.toBeNull();

    expect(fetchMock).not.toHaveBeenCalled();
    expect(manager.getAuth()).toBeNull();
  });

  it('forces explicit legacy migration when an unexpired hospital JWT is rejected', async () => {
    const manager = new SessionManager('doctor-legacy-migration', 'DOCTOR');
    const legacyToken = `header.${btoa(JSON.stringify({ sessionId: SESSION_ID }))}.signature`;
    manager.setAuth({
      accessToken: legacyToken,
      issuedAt: Date.now(),
      accessTokenLifetimeSeconds: 900,
    });
    document.cookie = 'hms-csrf-token=legacy-csrf';
    let apiAttempts = 0;
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/auth/refresh')) {
        return Promise.resolve(new Response(JSON.stringify({
          data: { accessToken: 'migrated-access', expiresIn: 900 },
        }), {
          status: 200,
          headers: { 'X-HMS-Refresh-Session-Id': SESSION_ID },
        }));
      }
      apiAttempts += 1;
      return Promise.resolve(new Response(null, { status: apiAttempts === 1 ? 401 : 200 }));
    });
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.apiFetch('/api/v1/appointments')).resolves.toMatchObject({ status: 200 });

    const refreshRequest = fetchMock.mock.calls.find(([url]) => String(url).includes('/auth/refresh'))[1];
    expect(refreshRequest.headers.get('X-HMS-Refresh-Protocol')).toBe('session-v2');
    expect(refreshRequest.headers.get('X-HMS-Refresh-Migration')).toBe('true');
    expect(refreshRequest.headers.get('X-HMS-Refresh-Session-Id')).toBe(SESSION_ID);
    expect(manager.getAuth()).toMatchObject({
      accessToken: 'migrated-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
    });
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

  it('clears a hospital session immediately and retries exact-session revocation when online', async () => {
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf-value`;
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({
      accessToken: 'doctor-access-secret',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
    });
    const fetchMock = vi.fn()
      .mockRejectedValueOnce(new TypeError('offline'))
      .mockResolvedValueOnce(new Response(null, { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.logout()).rejects.toThrow('logout remains pending');

    expect(manager.getAuth()).toBeNull();
    expect(tabStorage.getItem('doctor-session:access-token')).toBeNull();
    expect(storage.getItem(`hms-hospital-pending-logout:${SESSION_ID}`)).toBe('pending');
    expect([...Array(storage.length).keys()].map((index) => storage.key(index)).join(' '))
      .not.toContain('doctor-access-secret');

    await windowListeners.online[0]();

    expect(fetchMock).toHaveBeenCalledTimes(2);
    const [, options] = fetchMock.mock.calls[1];
    expect(fetchMock.mock.calls[1][0].pathname)
      .toBe(`/api/v1/auth/hospital/session-recovery-v2/${SESSION_ID}/logout`);
    expect(options.headers.get('X-HMS-Refresh-Session-Id')).toBe(SESSION_ID);
    expect(options.headers.has('X-CSRF-Token')).toBe(false);
    expect(options.headers.has('Authorization')).toBe(false);
    expect(storage.getItem(`hms-hospital-pending-logout:${SESSION_ID}`)).toBeNull();
  });

  it('prevents duplicate concurrent recovery logout requests for the same hospital session', async () => {
    let resolveRequest;
    const fetchMock = vi.fn(() => new Promise((resolve) => { resolveRequest = resolve; }));
    vi.stubGlobal('fetch', fetchMock);
    const manager = new SessionManager('doctor-session-duplicate', 'DOCTOR');
    manager.setAuth({
      accessToken: 'doctor-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
    });

    const first = manager.logout();
    const second = manager.logout();

    await Promise.resolve();
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock.mock.calls[0][0].pathname)
      .toBe(`/api/v1/auth/hospital/session-recovery-v2/${SESSION_ID}/logout`);
    resolveRequest(new Response(null, { status: 200 }));
    await expect(first).resolves.toBeUndefined();
    await expect(second).resolves.toBeUndefined();
  });

  it('drops invalid recovery proof without retaining an indefinite pending retry', async () => {
    const manager = new SessionManager('doctor-session-invalid-recovery', 'DOCTOR');
    manager.setAuth({
      accessToken: 'doctor-access',
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
    });
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 401 }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(manager.logout()).rejects.toThrow('Please sign in again');
    expect(storage.getItem(`hms-hospital-pending-logout:${SESSION_ID}`)).toBeNull();
    await Promise.all(['online', 'focus', 'pageshow'].flatMap((event) => (
      (windowListeners[event] || []).map((listener) => listener())
    )));
    expect(fetchMock).toHaveBeenCalledOnce();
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

  it('sends tenant Hospital V2 login without Authorization and keeps cookie credentials', async () => {
    const manager = new SessionManager('hospital-login-no-auth', 'HOSPITAL');
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await manager.apiFetch('/api/v1/auth/login', {
      method: 'POST',
      headers: { 'X-HMS-Refresh-Protocol': 'session-v2' },
      body: '{}',
    });

    const [url, options] = fetchMock.mock.calls[0];
    expect(url.origin).toBe('http://citycare.localhost:5173');
    expect(url.pathname).toBe('/api/v1/auth/login');
    expect(options.headers.has('Authorization')).toBe(false);
    expect(options.headers.get('X-HMS-Refresh-Protocol')).toBe('session-v2');
    expect(options.credentials).toBe('include');
  });

  it('does not send stale in-memory auth on login and preserves session CSRF headers', async () => {
    const manager = new SessionManager('hospital-login-stale-auth', 'HOSPITAL');
    manager.setAuth({ accessToken: 'stale-access-fixture', sessionId: SESSION_ID });
    document.cookie = `hms-hospital-csrf-${SESSION_ID}=csrf-fixture`;
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await manager.apiFetch('/api/v1/auth/login', {
      method: 'POST',
      headers: { 'X-HMS-Refresh-Protocol': 'session-v2' },
      body: '{}',
    });

    const [, options] = fetchMock.mock.calls[0];
    expect(options.headers.has('Authorization')).toBe(false);
    expect(options.headers.get('X-CSRF-Token')).toBe('csrf-fixture');
    expect(options.headers.get('X-HMS-Refresh-Protocol')).toBe('session-v2');
    expect(options.credentials).toBe('include');
  });

  it('keeps bearer authorization on authenticated API requests', async () => {
    const manager = new SessionManager('hospital-authenticated-request', 'HOSPITAL_ADMIN');
    manager.setAuth({ accessToken: 'active-access-fixture' });
    const fetchMock = vi.fn().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await manager.apiFetch('/api/v1/me');

    expect(fetchMock.mock.calls[0][1].headers.get('Authorization'))
      .toBe('Bearer active-access-fixture');
  });

  it('recovers a failed tenant session without leaving the hospital hostname', async () => {
    const manager = new SessionManager('doctor-session', 'DOCTOR');
    manager.setAuth({
      accessToken: 'expired-access', refreshToken: 'refresh-fixture',
      issuedAt: Date.now(), accessTokenLifetimeSeconds: 900,
    });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 401 })));

    await manager.apiFetch('/api/v1/appointments');

    expect(location.replace).toHaveBeenCalledWith('/login');
    expect(location.origin).toBe('http://citycare.localhost:5173');
    expect(manager.getAuth()).toBeNull();
  });

  it('discards a protected API response that completes after the session is cleared', async () => {
    const manager = new SessionManager('doctor-request-race', 'DOCTOR');
    manager.setAuth({ accessToken: 'old-doctor-session' });
    let resolveRequest;
    vi.stubGlobal('fetch', vi.fn(() => new Promise((resolve) => { resolveRequest = resolve; })));

    const request = manager.apiFetch('/api/v1/appointments');
    manager.clearAuth();
    resolveRequest(new Response(JSON.stringify({ data: ['previous user data'] }), { status: 200 }));

    const response = await request;
    expect(response.status).toBe(401);
    await expect(response.json()).rejects.toThrow();
    expect(manager.getAuth()).toBeNull();
  });

  it('does not let an in-flight refresh overwrite a replacement hospital session', async () => {
    const manager = new SessionManager('doctor-refresh-race', 'DOCTOR');
    manager.setAuth({
      accessToken: 'old-access',
      issuedAt: Date.now() - 14 * 60 * 1000,
      accessTokenLifetimeSeconds: 900,
    });
    let resolveRefresh;
    let refreshSignal;
    vi.stubGlobal('fetch', vi.fn((url, options) => {
      if (String(url).includes('/api/v1/auth/refresh')) {
        refreshSignal = options.signal;
        return new Promise((resolve) => { resolveRefresh = resolve; });
      }
      return Promise.resolve(new Response('{}', { status: 401 }));
    }));

    const request = manager.apiFetch('/api/v1/appointments');
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(resolveRefresh).toBeDefined();
    manager.clearAuth();
    expect(refreshSignal.aborted).toBe(true);
    manager.setAuth({ accessToken: 'new-access' });
    resolveRefresh(new Response(JSON.stringify({
      data: { accessToken: 'stale-refreshed-access', expiresIn: 900 },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));

    await request;
    expect(manager.getAuth().accessToken).toBe('new-access');
  });
});
