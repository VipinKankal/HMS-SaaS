import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export function collectionFromResponse(value, name) {
  if (Array.isArray(value)) return value
  if (Array.isArray(value?.content)) return value.content
  throw new Error(`The ${name} service returned an invalid collection response.`)
}

export async function getAdmissions({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/receptionist/ipd/admissions', { params: { page: 0, size: 50 }, signal })
  return collectionFromResponse(unwrapApiResponse(response), 'admissions')
}

export async function getBeds({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/receptionist/ipd/beds', { params: { page: 0, size: 100 }, signal })
  return collectionFromResponse(unwrapApiResponse(response), 'beds')
}

export async function createAdmissionRequest(values, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post('/admission-requests', values, { signal })
  return unwrapApiResponse(response)
}
