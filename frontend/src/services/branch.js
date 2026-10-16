import { apiClient, unwrapApiResponse } from '../lib/axios';

export const branchService = {
  async list(params = {}) {
    const response = await apiClient.get('/branches', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/branches/${id}`);
    return unwrapApiResponse(response);
  },

  async create(branch) {
    const response = await apiClient.post('/branches', branch);
    return unwrapApiResponse(response);
  },

  async update(id, branch) {
    const response = await apiClient.put(`/branches/${id}`, branch);
    return unwrapApiResponse(response);
  },

  async changeStatus(id, status) {
    const response = await apiClient.patch(`/branches/${id}/status`, { status });
    return unwrapApiResponse(response);
  },
};
