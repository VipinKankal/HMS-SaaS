import { apiClient, unwrapApiResponse } from '../../../api/client.js'
import { getRuntimeConfig } from '../../../shared/utils/config.js'

export { apiClient, unwrapApiResponse }

export class ApiError extends Error {
  constructor(message, { status = null, code = null, cause = null } = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.cause = cause
  }
}

export function assertApiConfiguration() {
  getRuntimeConfig()
}

export function normalizeServiceError(error) {
  if (error instanceof ApiError) return error
  return error
}
