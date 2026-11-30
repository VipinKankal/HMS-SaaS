import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor } from '@testing-library/react';

const onboardingApi = vi.hoisted(() => ({
  list: vi.fn(),
  decide: vi.fn(),
}));

vi.mock('../../services/api/ownerOnboardingApi', () => ({
  ownerOnboardingApi: onboardingApi,
}));

import OwnerPlanRecommendations from './OwnerPlanRecommendations';

const recommendation = {
  id: 'onboarding-1',
  branchName: 'gajanan hospital',
  recommendedPlanName: 'Free Plan',
  recommendedPlanPrice: 0,
  recommendedPlanCurrencyCode: 'INR',
  planRecommendationStatus: 'PENDING_OWNER_CONFIRMATION',
  visitStatus: 'COMPLETED',
  verificationReport: 'Site visit report is ready.',
};

describe('OwnerPlanRecommendations', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    onboardingApi.list.mockResolvedValue([recommendation]);
    onboardingApi.decide.mockResolvedValue({ ...recommendation, planRecommendationStatus: 'ACCEPTED' });
  });

  afterEach(cleanup);

  it('lets the owner accept a recommended plan and shows the next approval step', async () => {
    const user = userEvent.setup();
    onboardingApi.list.mockResolvedValueOnce([recommendation]).mockResolvedValueOnce([]);
    render(<OwnerPlanRecommendations />);

    expect(await screen.findByText('Free Plan')).toBeTruthy();
    expect(screen.getByText('Site visit report is ready.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Accept recommendation' }));

    await waitFor(() => expect(onboardingApi.decide).toHaveBeenCalledWith(
      'onboarding-1',
      'ACCEPT',
      undefined
    ));
    expect((await screen.findByRole('status')).textContent).toContain(
      'The branch is now awaiting Super Admin final approval.'
    );
  });

  it('requires a reason before declining a site visit recommendation', async () => {
    const user = userEvent.setup();
    onboardingApi.list.mockResolvedValueOnce([recommendation]).mockResolvedValueOnce([]);
    render(<OwnerPlanRecommendations />);

    await user.type(
      await screen.findByRole('textbox', { name: 'Reason for gajanan hospital' }),
      'Please review the proposed plan.'
    );
    await user.click(screen.getByRole('button', { name: 'Decline recommendation' }));

    await waitFor(() => expect(onboardingApi.decide).toHaveBeenCalledWith(
      'onboarding-1',
      'REJECT',
      'Please review the proposed plan.'
    ));
  });
});
