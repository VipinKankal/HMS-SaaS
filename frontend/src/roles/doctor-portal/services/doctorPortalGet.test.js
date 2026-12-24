import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

vi.mock('../../../services/roleApiClient.js', () => ({
  roleApiFetch: vi.fn(),
}));

import { doctorPortalGet } from './doctorPortalGet.js';
import { roleApiFetch } from '../../../services/roleApiClient.js';

describe('doctor portal GET deduplication', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('shares an in-flight request across effect replay while honoring the old subscriber abort', async () => {
    let resolveRequest;
    const response = { clone: vi.fn() };
    response.clone.mockReturnValue(response);
    roleApiFetch.mockReturnValue(new Promise((resolve) => { resolveRequest = resolve; }));
    const firstController = new AbortController();
    const secondController = new AbortController();

    const first = doctorPortalGet('/api/v1/doctor/portal/diagnostics?page=0', {
      signal: firstController.signal,
      cache: 'no-store',
    });
    const second = doctorPortalGet('/api/v1/doctor/portal/diagnostics?page=0', {
      signal: secondController.signal,
      cache: 'no-store',
    });

    expect(roleApiFetch).toHaveBeenCalledTimes(1);
    expect(roleApiFetch.mock.calls[0][2].signal).not.toBe(firstController.signal);

    firstController.abort();
    await expect(first).rejects.toMatchObject({ name: 'AbortError' });
    resolveRequest(response);
    await expect(second).resolves.toBe(response);
    expect(response.clone).toHaveBeenCalledOnce();

    roleApiFetch.mockResolvedValue(response);
    await doctorPortalGet('/api/v1/doctor/portal/diagnostics?page=0', {
      cache: 'no-store',
    });
    expect(roleApiFetch).toHaveBeenCalledTimes(2);
  });
});
