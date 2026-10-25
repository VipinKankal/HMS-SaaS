import { apiClient, unwrapApiResponse } from './client';
const root = '/owner/doctor-fees';
export const doctorFeesApi = {
  async list(params) { return unwrapApiResponse(await apiClient.get(root, { params })); },
  async history(params, upcoming = false) { return unwrapApiResponse(await apiClient.get(`${root}/${upcoming ? 'upcoming' : 'history'}`, { params })); },
  async preview(payload) { return unwrapApiResponse(await apiClient.post(`${root}/preview`, payload)); },
  async revise(payload) { return unwrapApiResponse(await apiClient.post(`${root}/bulk-revision/preview`, payload)); },
  async publish(operationId) { return unwrapApiResponse(await apiClient.post(`${root}/publish`, { operationId })); },
  async analytics(params) { return unwrapApiResponse(await apiClient.get(`${root}/analytics`, { params })); },
  async import(file) { const data = new FormData(); data.append('file', file); return unwrapApiResponse(await apiClient.post(`${root}/import/validate`, data)); },
  async download(path, params) {
    const response = await apiClient.get(`${root}/${path}`, { params, responseType: 'blob' });
    const url = URL.createObjectURL(response.data); const anchor = document.createElement('a');
    anchor.href = url; anchor.download = `${path === 'import-template' ? 'doctor-fee-template' : 'doctor-fees'}.${params?.format === 'xlsx' ? 'xlsx' : 'csv'}`;
    anchor.click(); URL.revokeObjectURL(url);
  },
};
