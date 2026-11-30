import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('../../../../services/apiClient.js', () => ({ apiFetch: vi.fn() }));

import { apiFetch } from '../../../../services/apiClient.js';
import { ownerOnboardingApi } from './ownerOnboardingApi.js';

describe('ownerOnboardingApi', () => {
  beforeEach(() => vi.clearAllMocks());

  it('lists only recommendations awaiting an owner decision', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: [
          { id: 'pending', planRecommendationStatus: 'PENDING_OWNER_CONFIRMATION' },
          { id: 'accepted', planRecommendationStatus: 'ACCEPTED' },
        ],
      }),
    });

    await expect(ownerOnboardingApi.list()).resolves.toEqual([
      { id: 'pending', planRecommendationStatus: 'PENDING_OWNER_CONFIRMATION' },
    ]);
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/owner/onboarding');
  });

  it('submits the owner decision to the scoped onboarding endpoint', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: { id: 'onboarding-1' } }),
    });

    await ownerOnboardingApi.decide('onboarding-1', 'REJECT', 'Reason required');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/owner/onboarding/onboarding-1/plan-recommendation/decision',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ decision: 'REJECT', reason: 'Reason required' }),
      })
    );
  });
});
