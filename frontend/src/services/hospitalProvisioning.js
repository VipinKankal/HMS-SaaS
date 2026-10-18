import { apiClient, unwrapApiResponse } from '../lib/axios';

export const hospitalProvisioningService = {
  async create(payload, idempotencyKey) {
    const response = await apiClient.post('/super-admin/hospital-provisioning', payload, {
      headers: { 'Idempotency-Key': idempotencyKey },
    });
    return unwrapApiResponse(response);
  },
};
