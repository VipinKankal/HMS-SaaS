import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export function mapAppointment(appt) {
  const start = appt.scheduledStartAt ? new Date(appt.scheduledStartAt) : null
  return {
    id: String(appt.id),
    patientId: String(appt.patientId),
    patientName: appt.patientName || '',
    mrn: appt.patientMrn || '',
    doctorId: String(appt.doctorId),
    doctorName: appt.doctorDisplayName || '',
    department: appt.departmentName || '',
    date: start ? start.toISOString().slice(0, 10) : '',
    time: start ? `${String(start.getUTCHours()).padStart(2, '0')}:${String(start.getUTCMinutes()).padStart(2, '0')}` : '',
    appointmentType: appt.appointmentTypeName || '',
    fee: Number(appt.bookingFee || 0),
    paymentStatus: appt.paymentStatus || 'Unpaid',
    status: appt.status || 'Booked',
    token: appt.opdToken || null,
    identityVerified: false,
    departmentId: String(appt.departmentId || ''),
    appointmentTypeId: String(appt.appointmentTypeId || ''),
  }
}

export async function getAppointments({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/appointments', { params: { page: 0, size: 100 }, signal })
  const page = unwrapApiResponse(response)
  return (page.content || []).map(mapAppointment)
}

export async function getAppointment(appointmentId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get(`/appointments/${encodeURIComponent(appointmentId)}`, { signal })
  return mapAppointment(unwrapApiResponse(response))
}

export async function createAppointment(values, { signal } = {}) {
  assertApiConfiguration()
  const { patientName, patientMrn, ...request } = values
  const response = await apiClient.post('/appointments', request, { signal })
  return unwrapApiResponse(response)
}

export async function cancelAppointment(appointmentId, reason, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/appointments/${encodeURIComponent(appointmentId)}/cancel`, { reason }, { signal })
  return unwrapApiResponse(response)
}

export async function rescheduleAppointment(appointmentId, { date, time }, { signal } = {}) {
  assertApiConfiguration()
  const current = await getAppointment(appointmentId, { signal })
  const start = new Date(`${date}T${time}:00Z`)
  const end = new Date(start.getTime() + 30 * 60 * 1000)
  const request = {
    patientId: current.patientId,
    doctorId: current.doctorId,
    departmentId: current.departmentId,
    appointmentTypeId: current.appointmentTypeId,
    scheduledStartAt: start.toISOString(),
    scheduledEndAt: end.toISOString(),
    reason: current.reason || '',
    notes: '',
  }
  const response = await apiClient.put(`/appointments/${encodeURIComponent(appointmentId)}`, request, { signal })
  return unwrapApiResponse(response)
}

export async function requestCheckIn(appointmentId, payload, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/appointments/${encodeURIComponent(appointmentId)}/check-in`, {}, { signal })
  return unwrapApiResponse(response)
}

export async function requestNoShow(appointmentId, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/appointments/${encodeURIComponent(appointmentId)}/no-show`, {}, { signal })
  return unwrapApiResponse(response)
}

export async function getAvailableSlots(params, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/appointments/available-slots', { params, signal })
  return unwrapApiResponse(response) || []
}

export async function getConsultationFee(params, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/appointments/consultation-fee', { params, signal })
  return unwrapApiResponse(response)
}

export async function getAppointmentTypes({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/appointment-types', { params: { status: 'ACTIVE', page: 0, size: 100 }, signal })
  const page = unwrapApiResponse(response)
  return (page.content || []).map((type) => ({
    id: String(type.id),
    name: type.name,
    code: type.code,
    durationMinutes: type.durationMinutes,
    defaultFee: Number(type.defaultFee || 0),
  }))
}
