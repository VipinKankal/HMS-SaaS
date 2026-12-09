import { apiFetch } from '../../../../services/apiClient.js';

async function responseData(response) {
  const payload = await response.json().catch(() => null);
  const errorMessage = payload?.message || payload?.error?.message;
  if (!response.ok) throw new Error(errorMessage || `API request failed (${response.status})`);
  if (payload?.success === false) throw new Error(errorMessage || 'The request failed.');
  return payload?.data ?? payload;
}

export const ownerManagementApi = {
  async branches() {
    const response = await apiFetch('/api/v1/owner/ipd-pricing/branches');
    const data = await responseData(response);
    if (!Array.isArray(data)) throw new Error('The branch list response was invalid.');
    return data.map((branch) => ({
      id: String(branch.id),
      name: branch.name,
      mainBranch: branch.is_main_branch === true,
    }));
  },
  async doctors(branchId) {
    const query = branchId ? `?branchId=${encodeURIComponent(branchId)}` : '';
    const response = await apiFetch(`/api/v1/owner/monitoring/doctors${query}`);
    return responseData(response);
  },
  async staff(branchId, page = 0, size = 100) {
    const query = new URLSearchParams({ page: String(page), size: String(size) });
    if (branchId) query.set('branchId', branchId);
    const response = await apiFetch(`/api/v1/staff/directory?${query}`);
    return responseData(response);
  },
};
