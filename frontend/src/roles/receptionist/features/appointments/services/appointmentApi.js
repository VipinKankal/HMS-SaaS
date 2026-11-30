import { getSessionManager } from '../../../../../services/sessionManager';

async function readApiResponse(response, label) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const message = body?.message || body?.error?.message;
    const details = Array.isArray(body?.error?.details) ? body.error.details : [];
    const summary = details.length > 0 ? `${message || 'Request failed'}: ${details.join('; ')}` : message;
    throw new Error(summary || `${label} request failed (${response.status}).`);
  }
  return body?.data ?? body;
}

function receptionistFetch(path, options) {
  return getSessionManager('RECEPTIONIST').apiFetch(path, options);
}

export async function fetchAppointmentList({
  date,
  status,
  doctorId,
  patientId,
  from,
  to,
  page = 0,
  size = 20,
} = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (date) params.set('date', date);
  if (status) params.set('status', status);
  if (doctorId) params.set('doctorId', doctorId);
  if (patientId) params.set('patientId', patientId);
  if (from) params.set('from', from);
  if (to) params.set('to', to);
  const response = await receptionistFetch(
    `/api/v1/appointments?${params.toString()}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Appointment list');
}

export async function fetchAvailableSlots({
  doctorId,
  departmentId,
  date,
  durationMinutes = 30,
} = {}) {
  const params = new URLSearchParams({
    doctorId,
    departmentId,
    date,
    durationMinutes: String(durationMinutes),
  });
  const cleaned = [...params.entries()].filter(([k]) => k && params.get(k) !== '').reduce(
    (acc, [k, v]) => ({ ...acc, [k]: v }), {}
  );
  const query = new URLSearchParams(cleaned).toString();
  const response = await receptionistFetch(
    `/api/v1/appointments/available-slots?${query}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Available slots');
}

export async function fetchConsultationFee({
  doctorId,
  appointmentTypeId,
  patientId,
  scheduledAt,
} = {}) {
  const params = new URLSearchParams({
    doctorId,
    appointmentTypeId,
    patientId: patientId ?? '',
    scheduledAt: scheduledAt ?? '',
  });
  const cleaned = [...params.entries()].filter(([k]) => k && params.get(k) !== '').reduce(
    (acc, [k, v]) => ({ ...acc, [k]: v }), {}
  );
  const query = new URLSearchParams(cleaned).toString();
  const response = await receptionistFetch(
    `/api/v1/appointments/consultation-fee?${query}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Consultation fee');
}

export async function createAppointment(payload) {
  const headers = { 'Content-Type': 'application/json' };
  const response = await receptionistFetch('/api/v1/appointments', {
    method: 'POST',
    headers,
    body: JSON.stringify(payload),
  });
  return readApiResponse(response, 'Appointment creation');
}

export async function updateAppointment(id, payload) {
  const headers = { 'Content-Type': 'application/json' };
  const response = await receptionistFetch(`/api/v1/appointments/${id}`, {
    method: 'PUT',
    headers,
    body: JSON.stringify(payload),
  });
  return readApiResponse(response, 'Appointment update');
}

export async function cancelAppointment(id) {
  const headers = { 'Content-Type': 'application/json' };
  const response = await receptionistFetch(`/api/v1/appointments/${id}/cancel`, {
    method: 'POST',
    headers,
  });
  return readApiResponse(response, 'Appointment cancellation');
}

export async function confirmAppointment(id) {
  const response = await receptionistFetch(`/api/v1/appointments/${encodeURIComponent(id)}/confirm`, {
    method: 'POST',
  });
  return readApiResponse(response, 'Appointment confirmation');
}

export async function checkInAppointment(id) {
  const response = await receptionistFetch(`/api/v1/appointments/${encodeURIComponent(id)}/check-in`, {
    method: 'POST',
  });
  return readApiResponse(response, 'Appointment check-in');
}

export async function fetchDepartments(branchId) {
  const response = await receptionistFetch(
    `/api/v1/departments?branchId=${encodeURIComponent(branchId)}&status=ACTIVE&page=0&size=100`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Departments');
}

export async function fetchAppointmentTypes() {
  const response = await receptionistFetch(
    `/api/v1/appointment-types?status=ACTIVE&page=0&size=100`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Appointment types');
}

export async function fetchReceptionistDoctors() {
  const response = await receptionistFetch(
    `/api/v1/doctors?status=ACTIVE&page=0&size=100`,
    { method: 'GET' }
  );
  const payload = await readApiResponse(response, 'Doctors');
  return payload?.content ?? [];
}

export async function fetchDoctorSchedules(doctorId) {
  const response = await receptionistFetch(
    `/api/v1/doctors/${encodeURIComponent(doctorId)}/schedules?page=0&size=100`,
    { method: 'GET' }
  );
  const payload = await readApiResponse(response, 'Doctor schedules');
  return payload?.content ?? [];
}

export async function fetchGenderMasters() {
  const response = await receptionistFetch('/api/v1/gender-masters?status=ACTIVE&page=0&size=50', {
    method: 'GET',
  });
  const payload = await readApiResponse(response, 'Gender masters');
  return payload?.content ?? [];
}

export async function fetchPatientDirectory({ query = '', status = '', page = 0, size = 100 } = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (query) params.set('q', query);
  if (status) params.set('status', status);
  const response = await receptionistFetch(
    `/api/v1/patients?${params.toString()}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Patient directory');
}

export async function fetchBookingDoctors() {
  const doctors = await fetchReceptionistDoctors();
  const entries = await Promise.all(
    doctors.map(async (doctor) => {
      const schedules = await fetchDoctorSchedules(doctor.id);
      return [doctor.id, schedules];
    })
  );
  return { doctors, schedulesByDoctor: new Map(entries) };
}

export function readAuth() {
  return getSessionManager('RECEPTIONIST').getAuth() ?? null;
}

function decodeToken(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(payload.padEnd(4 * Math.ceil(payload.length / 4), '=')));
  } catch {
    return null;
  }
}

export function getReceptionistContext() {
  const auth = readAuth();
  const claims = auth?.accessToken ? decodeToken(auth.accessToken) : null;
  const branchId = claims?.branchId ?? auth?.branches?.[0]?.id ?? null;
  const branchName = auth?.branches?.find((b) => b.id === branchId)?.name ?? auth?.branches?.[0]?.name ?? 'Current branch';
  return { branchId, branchName };
}

