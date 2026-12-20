import { vi, it, expect, describe, afterEach, beforeEach } from 'vitest';

import { createOwnerApiClient } from './ownerPortalClient';
import { getSessionManager } from '../../../services/sessionManager';

describe('owner API client transport', () => {
  const createStorage = () => {
    const values = new Map();
    return {
      clear: () => values.clear(),
      getItem: (key) => values.get(key) ?? null,
      removeItem: (key) => values.delete(key),
      setItem: (key, value) => values.set(key, String(value)),
    };
  };
  let storage;

  beforeEach(() => {
    storage = createStorage();
    vi.stubGlobal('localStorage', storage);
    vi.stubGlobal('window', {
      location: { origin: 'http://localhost', pathname: '/hospital-owner', assign: vi.fn() },
      localStorage: storage,
    });
    getSessionManager('HOSPITAL_OWNER').setAuth({ accessToken: 'owner-token' });
  });

  afterEach(() => {
    storage.clear();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('uses the shared owner session and preserves the response contract', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: { id: 'org-1' },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    const client = createOwnerApiClient({ baseURL: '', accessToken: 'owner-token' });

    const response = await client.get('/api/v1/owner/organization', {
      params: { organizationId: 'org-1', size: 20 },
    });

    expect(response.data).toEqual({ success: true, data: { id: 'org-1' } });
    expect(fetchMock.mock.calls[0][0].href).toContain('/api/v1/owner/organization?organizationId=org-1&size=20');
    expect(fetchMock.mock.calls[0][1].headers.get('Authorization')).toBe('Bearer owner-token');
  });

  it('rejects non-success responses with a response payload', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({
      success: false,
      message: 'Forbidden',
    }), { status: 403, headers: { 'Content-Type': 'application/json' } }));
    const client = createOwnerApiClient({ baseURL: '', accessToken: 'owner-token' });

    await expect(client.get('/api/v1/owner/organization')).rejects.toMatchObject({
      message: 'Forbidden',
      response: { status: 403, data: { success: false, message: 'Forbidden' } },
    });
  });
});
