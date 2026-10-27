import { apiClient, unwrapApiResponse } from './client';

export const billingService = {
  async issueBill(id) {
    return unwrapApiResponse(await apiClient.post(`/patient-bills/${id}/issue`));
  },
  async listBills(params = {}) {
    const response = await apiClient.get('/patient-bills', { params });
    return unwrapApiResponse(response);
  },

  async getBill(id) {
    const response = await apiClient.get(`/patient-bills/${id}`);
    return unwrapApiResponse(response);
  },

  async createBill(billData) {
    const response = await apiClient.post('/patient-bills', billData);
    return unwrapApiResponse(response);
  },

  async recordPayment(billId, paymentData) {
    const response = await apiClient.post(`/patient-bills/${billId}/payments`, paymentData, {
      headers: { 'Idempotency-Key': globalThis.crypto?.randomUUID?.() },
    });
    return unwrapApiResponse(response);
  },

  async requestRefund(refundData) {
    const response = await apiClient.post('/patient-refunds', refundData);
    return unwrapApiResponse(response);
  },

  async listReceipts(params = {}) {
    const response = await apiClient.get('/patient-receipts', { params });
    return unwrapApiResponse(response);
  },
};
