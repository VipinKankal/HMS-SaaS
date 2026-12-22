import { apiRequest } from './apiClient';

export const servicePricingApi = {
  getDoctorFees: (branchId) =>
    apiRequest(`/api/v1/pricing/doctor-fees?branchId=${encodeURIComponent(branchId)}`),

  getBranches: () => apiRequest('/api/v1/me/branches'),

  getLaboratoryPricing: (branchId, search = '', options = {}) => {
    const query = new URLSearchParams();
    if (branchId) query.set('branchId', branchId);
    if (search) query.set('search', search);
    return apiRequest(`/api/v1/laboratory/pricing${query.size ? `?${query}` : ''}`, options);
  },

  getRadiologyPricing: (branchId, search = '', options = {}) => {
    const query = new URLSearchParams();
    if (branchId) query.set('branchId', branchId);
    if (search) query.set('search', search);
    return apiRequest(`/api/v1/owner/radiology-pricing/services${query.size ? `?${query}` : ''}`, options);
  },

  getIpdPricing: (branchId, search = '', page = 0, size = 100) => {
    const query = new URLSearchParams();
    if (branchId) query.set('branchId', branchId);
    if (search) query.set('search', search);
    query.set('page', String(page));
    query.set('size', String(size));
    return apiRequest(`/api/v1/owner/ipd-pricing/packages?${query}`);
  },

  updatePrice: (recordId, payload) =>
    apiRequest(`/api/v1/pricing/${encodeURIComponent(recordId)}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),

  getPriceHistory: (recordId) =>
    apiRequest(`/api/v1/pricing/${encodeURIComponent(recordId)}/history`),
};
