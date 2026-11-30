import { beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('./apiClient', () => ({ apiRequest: vi.fn() }));

import { apiRequest } from './apiClient';
import { doctorFeeApi } from './doctorFeeApi';

describe('doctorFeeApi', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('uses the branch version as the revision base, not an inherited central version', async () => {
    apiRequest.mockResolvedValue({
      success: true,
      data: {
        items: [
          {
            doctorId: 'doctor-inherited',
            branchId: 'branch-1',
            name: 'Dr. Inherited',
            pricingStatus: 'CONFIGURED',
            effective: {
              versionId: 'central-version-2',
              newFee: 1200,
              followUpFee: 600,
              versionNumber: 2,
            },
            centralBaseVersionId: 'central-version-2',
            branchBaseVersionId: null,
          },
          {
            doctorId: 'doctor-override',
            branchId: 'branch-1',
            name: 'Dr. Override',
            pricingStatus: 'CONFIGURED',
            effective: {
              versionId: 'branch-version-3',
              newFee: 1500,
              followUpFee: 700,
              versionNumber: 3,
            },
            centralBaseVersionId: 'central-version-2',
            branchBaseVersionId: 'branch-version-3',
          },
        ],
      },
    });

    const records = await doctorFeeApi.list('branch-1');

    expect(records[0]).toMatchObject({
      baseVersionId: null,
      effectiveVersionId: 'central-version-2',
      price: 1200,
      followUpFee: 600,
    });
    expect(records[1]).toMatchObject({
      baseVersionId: 'branch-version-3',
      effectiveVersionId: 'branch-version-3',
    });
  });
});
