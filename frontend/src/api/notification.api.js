import { apiClient, unwrapApiResponse } from './client';

const data = (response) => unwrapApiResponse(response);

export const notificationApi = {
  async list({ page = 0, size = 20, unreadOnly = false } = {}) {
    return data(await apiClient.get('/notifications', { params: { page, size, unreadOnly } }));
  },
  async unreadCount() {
    const result = data(await apiClient.get('/notifications/unread-count'));
    return Number(result?.count || 0);
  },
  async markRead(id) {
    return data(await apiClient.post(`/notifications/${id}/read`));
  },
  async markAllRead() {
    return data(await apiClient.post('/notifications/read-all'));
  },
  async clearAll() {
    return data(await apiClient.post('/notifications/clear-all'));
  },
  async clearOne(id) {
    return data(await apiClient.post(`/notifications/${id}/clear`));
  },
};
