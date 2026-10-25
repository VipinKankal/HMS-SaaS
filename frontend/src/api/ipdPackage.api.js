import { apiClient, unwrapApiResponse } from './client';
const unwrap = async (request) => unwrapApiResponse(await request);
export const ipdPackageApi = {
  list: (params) => unwrap(apiClient.get('/hospital-admin/ipd-packages', { params })),
  get: (id) => unwrap(apiClient.get(`/hospital-admin/ipd-packages/${id}`)),
  history: (id) => unwrap(apiClient.get(`/hospital-admin/ipd-packages/${id}/versions`)),
  options: (params) => unwrap(apiClient.get('/hospital-admin/ipd-package-options', { params })),
  create: (data) => unwrap(apiClient.post('/hospital-admin/ipd-packages', data)),
  newVersion: (id, data) => unwrap(apiClient.post(`/hospital-admin/ipd-packages/${id}/versions`, data)),
  duplicate: (id, data) => unwrap(apiClient.post(`/hospital-admin/ipd-packages/${id}/duplicate`, data)),
  setStatus: (id, status) => unwrap(apiClient.patch(`/hospital-admin/ipd-packages/${id}/status`, { status })),
};
