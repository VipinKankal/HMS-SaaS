import { apiClient, unwrapApiResponse, assertApiConfiguration } from './apiClient.js'

export async function getNotifications({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/notifications', { params: { page: 0, size: 50 }, signal })
  return unwrapApiResponse(response) || []
}

export async function getUnreadCount({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/notifications/unread-count', { signal })
  const data = unwrapApiResponse(response)
  return Number(data?.count || data || 0)
}

export async function markNotificationRead(notificationId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/notifications/${encodeURIComponent(notificationId)}/read`, {}, { signal })
  return unwrapApiResponse(response)
}

export async function markAllNotificationsRead({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post('/notifications/read-all', {}, { signal })
  return unwrapApiResponse(response)
}

export async function clearNotification(notificationId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/notifications/${encodeURIComponent(notificationId)}/clear`, {}, { signal })
  return unwrapApiResponse(response)
}

export async function clearAllNotifications({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post('/notifications/clear-all', {}, { signal })
  return unwrapApiResponse(response)
}
