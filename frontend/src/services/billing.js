import { apiClient, unwrapApiResponse } from '../lib/axios';

export const billingService = {
  async listBills(params = {}) {
    const response = await apiClient.get('/patientbilling/bills', { params });
    return unwrapApiResponse(response);
  },

  async getBill(id) {
    const response = await apiClient.get(`/patientbilling/bills/${id}`);
    return unwrapApiResponse(response);
  },

  async createBill(billData) {
    const response = await apiClient.post('/patientbilling/bills', billData);
    return unwrapApiResponse(response);
  },

  async recordPayment(billId, paymentData) {
    const response = await apiClient.post(`/patientbilling/bills/${billId}/payments`, paymentData);
    return unwrapApiResponse(response);
  },

  async requestRefund(refundData) {
    const response = await apiClient.post('/patientbilling/refunds', refundData);
    return unwrapApiResponse(response);
  },
};