import { apiClient, unwrapApiResponse } from './client';
const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));
export const bedService = {
  list: (params) => get('/beds', params),
  get: (id) => get(`/beds/${id}`),
  options: () => get('/beds/options'),
  create: async (body) => unwrapApiResponse(await apiClient.post('/beds', body)),
  createBulk: async (body) => unwrapApiResponse(await apiClient.post('/beds/bulk', body)),
  update: async (id, body) => unwrapApiResponse(await apiClient.put(`/beds/${id}`, body)),
  completeCleaning: async (id) =>
    unwrapApiResponse(await apiClient.post(`/beds/${id}/cleaning-complete`)),
};
