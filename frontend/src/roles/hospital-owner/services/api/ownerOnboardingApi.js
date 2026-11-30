import { apiFetch } from '../../../../services/apiClient.js';

async function responseData(response) {
  const payload = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(payload?.error?.message || payload?.message || `Onboarding request failed (${response.status}).`);
  }
  if (payload?.success === false) {
    throw new Error(payload.error?.message || payload.message || 'Onboarding request failed.');
  }
  return payload?.data ?? payload;
}

export const ownerOnboardingApi = {
  async list() {
    const data = await responseData(await apiFetch('/api/v1/owner/onboarding'));
    if (!Array.isArray(data)) throw new Error('The branch recommendation response was invalid.');
    return data.filter((item) => item.planRecommendationStatus === 'PENDING_OWNER_CONFIRMATION');
  },

  async decide(onboardingId, decision, reason) {
    const response = await apiFetch(
      `/api/v1/owner/onboarding/${encodeURIComponent(onboardingId)}/plan-recommendation/decision`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          decision,
          ...(reason ? { reason } : {}),
        }),
      }
    );
    return responseData(response);
  },
};
