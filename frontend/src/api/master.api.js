import { apiClient, unwrapApiResponse } from './client';

const list = async (path, params = {}) => unwrapApiResponse(await apiClient.get(path, { params }));
export const masterService = {
  genders: (params) => list('/gender-masters', params),
  appointmentTypes: (params) => list('/appointment-types', params),
  departments: (params) => list('/departments', params),
  paymentMethods: (params) => list('/payment-methods', params),
};
