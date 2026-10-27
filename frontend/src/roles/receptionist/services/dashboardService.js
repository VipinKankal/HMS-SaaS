import { apiClient, unwrapApiResponse, assertApiConfiguration } from './apiClient.js'

export async function getDashboard({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/receptionist/dashboard', { signal })
  return unwrapApiResponse(response)
}

export async function getProfile({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/me', { signal })
  return unwrapApiResponse(response)
}
