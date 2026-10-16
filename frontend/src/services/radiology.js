import { apiClient, unwrapApiResponse } from '../lib/axios';

export const radiologyService = {
  async listOrders(params = {}) {
    const response = await apiClient.get('/radiology-orders', { params });
    return unwrapApiResponse(response);
  },

  async getOrder(id) {
    const response = await apiClient.get(`/radiology-orders/${id}`);
    return unwrapApiResponse(response);
  },

  async writeReport(orderId, data) {
    const response = await apiClient.post(`/radiology-orders/${orderId}/report`, data);
    return unwrapApiResponse(response);
  },

  async finalizeReport(orderId) {
    const response = await apiClient.post(`/radiology-orders/${orderId}/finalize`);
    return unwrapApiResponse(response);
  },

  async launchDicomViewer(orderId) {
    const response = await apiClient.post(`/radiology-orders/${orderId}/viewer`);
    return unwrapApiResponse(response);
  },
};