import { it, vi, expect, describe, beforeEach } from 'vitest';

const mocks = vi.hoisted(() => ({
  getLaboratoryPricing: vi.fn(),
  getRadiologyPricing: vi.fn(),
}));

vi.mock('../../../../hospital-owner/services/api/services-pricing/servicePricingApi', () => ({
  servicePricingApi: {
    getLaboratoryPricing: mocks.getLaboratoryPricing,
    getRadiologyPricing: mocks.getRadiologyPricing,
  },
}));

import { fetchBookableServices } from './serviceBookingApi';

describe('fetchBookableServices', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('uses branch pricing and excludes inactive and unpriced catalog entries', async () => {
    mocks.getLaboratoryPricing.mockResolvedValue({
      success: true,
      data: [
        {
          id: 'priced',
          name: 'CBC',
          code: 'CBC-1',
          status: 'ACTIVE',
          pricing_status: 'CONFIGURED',
          current_price: '250.50',
          category_name: 'Hematology',
          sample_type_name: 'Blood',
        },
        {
          id: 'unpriced',
          status: 'ACTIVE',
          current_price: null,
          pricing_status: 'PRICING_PENDING',
        },
        { id: 'inactive', status: 'INACTIVE', current_price: '100', pricing_status: 'CONFIGURED' },
      ],
    });

    await expect(fetchBookableServices('LAB', 'branch-1')).resolves.toEqual([
      {
        id: 'priced',
        name: 'CBC',
        code: 'CBC-1',
        price: 250.5,
        category: 'Hematology',
        sampleType: 'Blood',
        modality: '',
        bodyPart: '',
      },
    ]);
    expect(mocks.getLaboratoryPricing).toHaveBeenCalledWith('branch-1', '', {});
  });
});
