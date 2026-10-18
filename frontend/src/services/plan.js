import { apiClient, unwrapApiResponse } from '../lib/axios';

export const planService = {
  async list(params = {}) {
    const response = await apiClient.get('/plans', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/plans/${id}`);
    return unwrapApiResponse(response);
  },

  async create(plan) {
    const response = await apiClient.post('/plans', plan);
    return unwrapApiResponse(response);
  },

  async update(id, plan) {
    const response = await apiClient.put(`/plans/${id}`, plan);
    return unwrapApiResponse(response);
  },

  async delete(id) {
    const response = await apiClient.delete(`/plans/${id}`);
    return unwrapApiResponse(response);
  },
};
