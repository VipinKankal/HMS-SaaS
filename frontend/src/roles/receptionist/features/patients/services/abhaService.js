import { assertApiConfiguration } from '../../../services/apiClient.js'
import { isAbhaNumberFormatValid } from '../schemas/patientSchema.js'

export function normalizeAbhaNumber(value = '') {
  return String(value).replace(/\D/g, '').slice(0, 14)
}

export async function requestAbhaVerification(abhaNumber) {
  const normalized = normalizeAbhaNumber(abhaNumber)
  if (!isAbhaNumberFormatValid(normalized)) {
    throw new Error('Enter a valid 14-digit ABHA number.')
  }
  assertApiConfiguration()
  throw new Error('ABHA verification is not backed by a live backend endpoint in this release.')
}
