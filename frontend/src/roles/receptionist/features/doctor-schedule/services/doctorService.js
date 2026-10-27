import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export function mapDoctor(doctor) {
  return {
    id: String(doctor.id),
    name: doctor.specialization || 'Doctor',
    department: doctor.specialization || '',
    consultationFee: null,
    status: doctor.status || 'On duty',
    consultationDurationMinutes: doctor.consultationDurationMinutes || 15,
    medicalRegistrationNumber: doctor.medicalRegistrationNumber || '',
  }
}

export async function getDoctors({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/receptionist/doctors', { params: { page: 0, size: 100 }, signal })
  const page = unwrapApiResponse(response)
  return (page.content || []).map(mapDoctor)
}

export async function getDoctorSchedules(doctorId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get(`/receptionist/doctors/${encodeURIComponent(doctorId)}/schedules`, { params: { page: 0, size: 100 }, signal })
  const page = unwrapApiResponse(response)
  if (!Array.isArray(page?.content)) throw new Error('The doctor schedule service returned an invalid collection response.')
  return page.content
}
