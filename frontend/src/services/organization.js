import { apiClient, unwrapApiResponse } from '../lib/axios';

export const organizationService = {
  async list(params = {}) {
    const response = await apiClient.get('/organizations', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/organizations/${id}`);
    return unwrapApiResponse(response);
  },

  async create(organization) {
    const response = await apiClient.post('/organizations', organization);
    return unwrapApiResponse(response);
  },

  async update(id, organization) {
    const response = await apiClient.put(`/organizations/${id}`, organization);
    return unwrapApiResponse(response);
  },

  async changeStatus(id, status) {
    const response = await apiClient.patch(`/organizations/${id}/status`, { status });
    return unwrapApiResponse(response);
  },

  async delete(id, organizationName) {
    const response = await apiClient.delete(`/organizations/${id}`, { data: { organizationName } });
    return unwrapApiResponse(response);
  },
};
