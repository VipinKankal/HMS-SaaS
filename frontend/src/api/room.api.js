import { apiClient, unwrapApiResponse } from './client';
const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));
export const roomService = {
  list: (params) => get('/rooms', params),
  get: (id) => get(`/rooms/${id}`),
  create: async (body) => unwrapApiResponse(await apiClient.post('/rooms', body)),
  createBulk: async (body) => unwrapApiResponse(await apiClient.post('/rooms/bulk', body)),
  update: async (id, body) => unwrapApiResponse(await apiClient.put(`/rooms/${id}`, body)),
  beds: (params) => get('/beds', params),
  wards: (params) => get('/wards', { ...params, status: 'ACTIVE' }),
};
