import { apiClient, unwrapApiResponse } from '../lib/axios';

export const laboratoryService = {
  async listOrders(params = {}) {
    const response = await apiClient.get('/lab-orders', { params });
    return unwrapApiResponse(response);
  },

  async getOrder(id) {
    const response = await apiClient.get(`/lab-orders/${id}`);
    return unwrapApiResponse(response);
  },

  async collectSample(orderId, data) {
    const response = await apiClient.post(`/lab-orders/${orderId}/collect-sample`, data);
    return unwrapApiResponse(response);
  },

  async enterResult(orderId, data) {
    const response = await apiClient.post(`/lab-orders/${orderId}/results`, data);
    return unwrapApiResponse(response);
  },

  async verifyResult(orderId) {
    const response = await apiClient.post(`/lab-orders/${orderId}/verify`);
    return unwrapApiResponse(response);
  },

  async finalizeResult(orderId) {
    const response = await apiClient.post(`/lab-orders/${orderId}/finalize`);
    return unwrapApiResponse(response);
  },
};