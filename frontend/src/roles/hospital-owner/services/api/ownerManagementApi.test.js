import { it, vi, expect, describe, afterEach } from 'vitest';

import { apiFetch } from '../../../../services/apiClient.js';
import { ownerManagementApi } from './ownerManagementApi.js';

vi.mock('../../../../services/apiClient.js', () => ({
  apiFetch: vi.fn(),
}));

afterEach(() => vi.clearAllMocks());

describe('ownerManagementApi.staff', () => {
  it('requests the staff directory for the selected branch', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: { content: [{ id: 'staff-1' }] } }),
    });

    const result = await ownerManagementApi.staff('branch-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/staff/directory?page=0&size=100&branchId=branch-1'
    );
    expect(result.content).toEqual([{ id: 'staff-1' }]);
  });

  it('uses the backend error message from the API error envelope', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      json: async () => ({
        success: false,
        error: { message: 'Missing required permission: USER_VIEW' },
      }),
    });

    await expect(ownerManagementApi.staff('branch-1')).rejects.toThrow(
      'Missing required permission: USER_VIEW'
    );
  });
});
