import { apiClient, unwrapApiResponse } from './client';
const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));
export const wardService = {
  list: (params) => get('/wards', params), get: (id) => get(`/wards/${id}`),
  create: async (body) => unwrapApiResponse(await apiClient.post('/wards', body)),
  update: async (id, body) => unwrapApiResponse(await apiClient.put(`/wards/${id}`, body)),
  rooms: (params) => get('/rooms', params), beds: (params) => get('/beds', params),
};
