import { apiClient, unwrapApiResponse } from '../lib/axios';

export const companyService = {
  async list(params = {}) {
    const response = await apiClient.get('/companies', { params });
    return unwrapApiResponse(response);
  },

  async current() {
    const response = await apiClient.get('/companies/current');
    return unwrapApiResponse(response);
  },

  async create(company) {
    const response = await apiClient.post('/companies', company);
    return unwrapApiResponse(response);
  },

  async update(id, company) {
    const response = await apiClient.put(`/companies/${id}`, company);
    return unwrapApiResponse(response);
  },

  async changeStatus(id, status) {
    const response = await apiClient.patch(`/companies/${id}/status`, { status });
    return unwrapApiResponse(response);
  },
};
