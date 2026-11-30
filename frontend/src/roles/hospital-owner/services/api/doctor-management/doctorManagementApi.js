import { apiFetch } from '../../../../../services/apiClient.js';

async function readResponse(response) {
  const payload = await response.json().catch(() => null);
  if (!response.ok) throw new Error(payload?.message || `API request failed (${response.status})`);
  if (payload?.success === false) throw new Error(payload.message || 'The request failed.');
  return payload?.data ?? payload;
}

export const doctorManagementApi = {
  async getOverview(branchId) {
    const query = branchId ? `?branchId=${encodeURIComponent(branchId)}` : '';
    return readResponse(await apiFetch(`/api/v1/owner/monitoring/doctors${query}`));
  },
};
