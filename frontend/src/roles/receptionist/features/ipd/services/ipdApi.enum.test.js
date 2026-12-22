import { it, vi, expect, describe, afterEach } from 'vitest';

import { fetchAdmissionTypeOptions } from './ipdApi';
import { apiFetch } from '../../../../../services/apiClient';
import { getSessionManager } from '../../../../../services/sessionManager';

const { sessionApiFetch } = vi.hoisted(() => ({
  sessionApiFetch: vi.fn(),
}));

vi.mock('../../../../../services/apiClient', () => ({
  apiFetch: vi.fn(),
}));
vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: vi.fn(() => ({ apiFetch: sessionApiFetch })),
}));

function response(data) {
  return {
    ok: true,
    status: 200,
    json: async () => ({ data }),
  };
}

describe('admission type enum API', () => {
  afterEach(() => {
    vi.clearAllMocks();
  });

  it('loads enum options through the selected hospital session', async () => {
    const controller = new AbortController();
    const options = [{ code: 'EMERGENCY', label: 'Emergency' }];
    sessionApiFetch.mockResolvedValue(response(options));

    await expect(
      fetchAdmissionTypeOptions('RECEPTIONIST', { signal: controller.signal })
    ).resolves.toEqual(options);

    expect(getSessionManager).toHaveBeenCalledWith('RECEPTIONIST');
    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/admission-types/options',
      expect.objectContaining({ signal: controller.signal }),
    );
    expect(apiFetch).not.toHaveBeenCalled();
  });

  it('rejects malformed option responses', async () => {
    sessionApiFetch.mockResolvedValue(response([{ id: 'legacy-id', name: 'Legacy type' }]));

    await expect(fetchAdmissionTypeOptions('RECEPTIONIST')).rejects.toThrow(
      'The admission type options response is invalid.',
    );
  });
});
