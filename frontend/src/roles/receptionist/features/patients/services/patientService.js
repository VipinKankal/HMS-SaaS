import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export function mapDirectoryRow(row) {
  return {
    id: String(row.id),
    mrn: row.uhid,
    name: [row.firstName, row.middleName, row.lastName].filter(Boolean).join(' ') || 'Unnamed patient',
    dob: row.dateOfBirth ? String(row.dateOfBirth) : '',
    gender: '',
    mobile: row.phone || '',
    email: '',
    status: row.status || 'Active',
    abhaStatus: 'Not available',
    documentsStatus: 'Not available',
    createdAt: '',
    address: { line1: '', city: '', state: '', postalCode: '' },
    emergencyContact: { name: '', mobile: '' },
    documents: [],
    visits: [],
    timeline: [],
    familyGroupId: '',
    familyRelation: '',
  }
}

export function mapProfileResponse(profile) {
  return {
    id: String(profile.patientId),
    mrn: profile.uhid,
    name: profile.displayName || [profile.firstName, profile.middleName, profile.lastName].filter(Boolean).join(' ') || 'Unnamed patient',
    dob: profile.dateOfBirth || '',
    gender: profile.gender || '',
    mobile: profile.mobile || '',
    email: profile.email || '',
    status: profile.status || 'Active',
    abhaStatus: 'Not available',
    documentsStatus: (profile.documents && profile.documents.length) ? 'On file' : 'Not submitted',
    createdAt: '',
    address: { line1: '', city: '', state: '', postalCode: '' },
    emergencyContact: { name: '', mobile: '' },
    documents: (profile.documents || []).map((document) => ({
      id: String(document.documentId),
      type: document.documentType,
      fileName: document.fileName || 'Document',
      status: 'On file',
      addedAt: document.uploadedAt || '',
    })),
    visits: (profile.visits || []).map((visit) => ({
      id: String(visit.visitId),
      date: visit.visitDate ? String(visit.visitDate).split('T')[0] : '',
      department: visit.department || '',
      doctor: visit.doctorName || '',
      status: visit.status || 'Completed',
      token: visit.token != null ? String(visit.token) : null,
    })),
    timeline: [],
    familyGroupId: '',
    familyRelation: '',
  }
}

export async function getPatients({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/receptionist/patient-directory', {
    params: { q: '', status: '', page: 0, size: 50 },
    signal,
  })
  const page = unwrapApiResponse(response)
  return (page.content || []).map(mapDirectoryRow)
}

export async function getPatient(patientId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get(
    `/receptionist/patient-profile/${encodeURIComponent(patientId)}`,
    { signal },
  )
  return mapProfileResponse(unwrapApiResponse(response))
}

export async function createPatient(values, { signal } = {}) {
  assertApiConfiguration()
  const nameParts = String(values.name || '').trim().split(/\s+/)
  const firstName = nameParts.slice(0, -1).join(' ') || nameParts[0] || ''
  const lastName = nameParts.length > 1 ? nameParts.pop() : ''
  const dob = values.dob ? new Date(`${values.dob}T00:00:00`).toISOString().slice(0, 10) : ''
  const registrationPath = values.abhaMode === 'exception' ? 'NON_ABHA' : 'ABHA'
  const request = {
    firstName,
    lastName,
    dateOfBirth: dob,
    estimatedAgeYears: values.dob ? Math.floor((new Date().getFullYear() - new Date(dob).getFullYear())) : 0,
    genderId: values.genderId,
    mobileNumber: values.mobile || '',
    alternateMobile: '',
    emailAddress: values.email || '',
    addressLine: values.addressLine1 || '',
    city: values.city || '',
    state: '',
    pinCode: '',
    identityDocumentType: '',
    identityDocumentReference: '',
    abhaNumber: values.abhaNumber || '',
    emergencyContactName: values.emergencyName || '',
    emergencyContactNumber: values.emergencyMobile || '',
    emergencyContactRelationship: values.familyRelation || '',
    guardianName: '',
    registrationPath,
    relatedPatientId: values.familyPatientId || null,
    relationshipType: values.familyRelation || null,
  }
  const response = await apiClient.post('/receptionist/patient-registration', request, { signal })
  return unwrapApiResponse(response)
}

export async function getActiveGenders({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/gender-masters', { params: { status: 'ACTIVE', page: 0, size: 20 }, signal })
  const page = unwrapApiResponse(response)
  if (!Array.isArray(page?.content)) throw new Error('The gender service returned an invalid collection response.')
  return page.content.map((gender) => ({ id: String(gender.id), name: gender.name }))
}

export async function updatePatient(patientId, changes, { signal } = {}) {
  assertApiConfiguration()
  const request = {}
  if (changes.name) {
    const parts = String(changes.name).trim().split(/\s+/)
    request.firstName = parts.slice(0, -1).join(' ') || ''
    request.lastName = parts.pop() || ''
  }
  if (changes.dob) request.dateOfBirth = new Date(`${changes.dob}T00:00:00`).toISOString().slice(0, 10)
  const response = await apiClient.put(`/patients/${encodeURIComponent(patientId)}`, request, { signal })
  return unwrapApiResponse(response)
}

export async function linkFamilyMember(patientId, payload, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(
    `/patients/${encodeURIComponent(patientId)}/family-relationships`,
    { relatedPatientId: payload.familyPatientId, relationshipType: payload.relationship },
    { signal },
  )
  return unwrapApiResponse(response)
}

export async function getPatientDocuments(patientId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get(`/documents/patients/${encodeURIComponent(patientId)}`, { signal })
  return unwrapApiResponse(response) || []
}

export async function addDocumentSelection() {
  throw new Error('Document upload is not available: the backend requires file content and a document type identifier that this UI does not capture.')
}

export async function requestAbhaVerification() {
  throw new Error('ABHA verification is not backed by a live backend endpoint in this release.')
}

export async function requestAbhaException() {
  throw new Error('ABHA exception workflow is not backed by a live backend endpoint in this release.')
}

export async function getAbhaExceptionStatus() {
  throw new Error('ABHA exception status is not backed by a live backend endpoint in this release.')
}
