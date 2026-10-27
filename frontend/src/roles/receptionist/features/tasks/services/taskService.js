import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export async function getTasks({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/receptionist-tasks', { params: { page: 0, size: 50 }, signal })
  const page = unwrapApiResponse(response)
  return (page.content || []).map((task) => ({
    id: String(task.id),
    title: task.title || '',
    department: task.taskType || '',
    priority: task.priority || 'Normal',
    dueAt: task.dueAt || '',
    notes: task.notes || '',
    status: task.status || 'Open',
    createdAt: task.createdAt || '',
    patientId: String(task.patientId || ''),
  }))
}

export async function createTask(input, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post('/receptionist-tasks', input, { signal })
  return unwrapApiResponse(response)
}

export async function completeTask(taskId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/receptionist-tasks/${encodeURIComponent(taskId)}/complete`, {}, { signal })
  return unwrapApiResponse(response)
}

export async function cancelTask(taskId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/receptionist-tasks/${encodeURIComponent(taskId)}/cancel`, {}, { signal })
  return unwrapApiResponse(response)
}
