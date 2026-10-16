import { apiClient, unwrapApiResponse } from '../lib/axios';

export const subscriptionService = {
  async list(params = {}) {
    const response = await apiClient.get('/subscriptions', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/subscriptions/${id}`);
    return unwrapApiResponse(response);
  },

  async create(subscription) {
    const response = await apiClient.post('/subscriptions', subscription);
    return unwrapApiResponse(response);
  },

  async changeStatus(id, status) {
    const response = await apiClient.post(`/subscriptions/${id}/status`, { status });
    return unwrapApiResponse(response);
  },

  async activate(id) {
    const response = await apiClient.post(`/subscriptions/${id}/activate`);
    return unwrapApiResponse(response);
  },

  async cancel(id) {
    const response = await apiClient.post(`/subscriptions/${id}/cancel`);
    return unwrapApiResponse(response);
  },
};
