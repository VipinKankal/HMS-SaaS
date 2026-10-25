import { apiClient, unwrapApiResponse } from './client';
const root = '/owner/radiology-pricing';
const get = async (path, params) => unwrapApiResponse(await apiClient.get(`${root}${path}`, { params }));
export const radiologyPricingApi = {
  catalog: (params) => get('/services', params),
  history: (params) => get('/history', params),
  analytics: (params) => get('/analytics', params),
  preview: async (batch) => unwrapApiResponse(await apiClient.post(`${root}/preview`, batch)),
  publish: async (id) => unwrapApiResponse(await apiClient.post(`${root}/operations/${id}/publish`)),
  validate: async ({ file, mode }) => {
    const body = new FormData(); body.append('file', file); body.append('mode', mode);
    return unwrapApiResponse(await apiClient.post(`${root}/import/validate`, body));
  },
  download: async (view, branchId) => (await apiClient.get(`${root}${view === 'TEMPLATE' ? '/import-template' : '/export'}`, {
    params: { view, branchId: branchId || undefined }, responseType: 'blob',
  })).data,
  chargePreview: async (id) => unwrapApiResponse(await apiClient.get(`/radiology/billing/orders/${id}/preview`)),
  charge: async (id) => unwrapApiResponse(await apiClient.post(`/radiology/billing/orders/${id}/charge`)),
};
