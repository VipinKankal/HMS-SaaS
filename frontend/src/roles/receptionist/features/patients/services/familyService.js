import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export function validateFamilyAuthorization({ familyPatientId, relationship, authorizationConfirmed }) {
  if (!familyPatientId) return 'Select the family member to link.'
  if (!relationship) return 'Select the family relationship.'
  if (!authorizationConfirmed) return 'Confirm patient authorization before linking.'
  return ''
}

export function getFamilyMembers(patient, patients) {
  if (!patient?.familyGroupId) return []
  return patients.filter((item) => item.id !== patient.id && item.familyGroupId === patient.familyGroupId)
}

export async function linkFamilyMember(patientId, payload, { signal } = {}) {
  const validationError = validateFamilyAuthorization(payload)
  if (validationError) throw new Error(validationError)
  if (patientId === payload.familyPatientId) throw new Error('A patient cannot be linked to their own record.')
  assertApiConfiguration()
  const response = await apiClient.post(
    `/patients/${encodeURIComponent(patientId)}/family-relationships`,
    { relatedPatientId: payload.familyPatientId, relationshipType: payload.relationship },
    { signal },
  )
  return unwrapApiResponse(response)
}
