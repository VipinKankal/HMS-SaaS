import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('../../../../services/roleApiClient.js', () => ({
  roleApiFetch: vi.fn(),
}));

import { fetchConsultationRefundReport } from './ownerRefundApi.js';
import { roleApiFetch } from '../../../../services/roleApiClient.js';

describe('owner refund API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('requests a paged consultation refund report using owner authorization', async () => {
    const report = { content: [], totalPages: 0 };
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: report }),
    });

    await expect(fetchConsultationRefundReport({ page: 2, size: 50 })).resolves.toEqual(report);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'HOSPITAL_OWNER',
      '/api/v1/patient-refunds/consultation-report?page=2&size=50',
      { method: 'GET' }
    );
  });
});
