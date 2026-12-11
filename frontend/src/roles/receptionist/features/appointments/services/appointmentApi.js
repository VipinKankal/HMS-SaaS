import { roleApiFetch } from '../../../../../services/roleApiClient';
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
  return roleApiFetch('RECEPTIONIST', path, options);
}

function isUuid(value) {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
    String(value ?? '')
  );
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

export async function fetchAppointmentDetails(appointmentId) {
  const response = await receptionistFetch(
    `/api/v1/appointments/${encodeURIComponent(appointmentId)}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Appointment details');
}

export async function fetchAppointmentPaymentHistory(appointmentId) {
  const response = await receptionistFetch(
    `/api/v1/appointments/${encodeURIComponent(appointmentId)}/payments`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Appointment payment history');
}

export async function fetchRefundMethods() {
  const response = await receptionistFetch(
    '/api/v1/refund-methods?status=ACTIVE&page=0&size=100',
    { method: 'GET' }
  );
  const payload = await readApiResponse(response, 'Refund methods');
  return Array.isArray(payload) ? payload : payload?.content ?? [];
}

export async function requestPatientRefund(payload, idempotencyKey) {
  const response = await receptionistFetch('/api/v1/patient-refunds', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': idempotencyKey,
    },
    body: JSON.stringify(payload),
  });
  return readApiResponse(response, 'Patient refund');
}

export async function fetchPatientRefundReceipt(refundId) {
  const response = await receptionistFetch(
    `/api/v1/patient-refunds/${encodeURIComponent(refundId)}/receipt`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Patient refund receipt');
}

export async function collectAppointmentPayment(appointmentId, payload, idempotencyKey) {
  const response = await receptionistFetch(
    `/api/v1/appointments/${encodeURIComponent(appointmentId)}/payments`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': idempotencyKey,
      },
      body: JSON.stringify(payload),
    }
  );
  return readApiResponse(response, 'Appointment payment');
}

export async function collectMixedAppointmentPayment(appointmentId, payload, idempotencyKey) {
  const response = await receptionistFetch(
    `/api/v1/appointments/${encodeURIComponent(appointmentId)}/payments/mixed`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': idempotencyKey,
      },
      body: JSON.stringify(payload),
    }
  );
  return readApiResponse(response, 'Appointment mixed payment');
}

export async function fetchAppointmentBookingContext() {
  const response = await receptionistFetch('/api/v1/appointments/context/booking', {
    method: 'GET',
  });
  return readApiResponse(response, 'Appointment booking context');
}

export async function fetchConsultationFee({
  doctorId,
  appointmentTypeId,
  patientId,
  appointmentDate,
  appointmentTime,
} = {}) {
  const params = new URLSearchParams({
    doctorId,
    appointmentTypeId,
    patientId: patientId ?? '',
    appointmentDate: appointmentDate ?? '',
    appointmentTime: appointmentTime ?? '',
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

export async function fetchDepartments() {
  const response = await receptionistFetch('/api/v1/departments/booking-options', {
    method: 'GET',
  });
  const payload = await readApiResponse(response, 'Departments');
  const rows = Array.isArray(payload) ? payload : payload?.content;
  if (!Array.isArray(rows)) {
    throw new Error('Department list response was invalid.');
  }
  return rows.map((department) => {
    const id = department?.id ?? department?.departmentId;
    const name = department?.name ?? department?.departmentName;
    if (!isUuid(id) || !String(name ?? '').trim()) {
      throw new Error('Department list contains an invalid department record.');
    }
    return { ...department, id, name };
  });
}

export async function fetchAppointmentTypes() {
  const response = await receptionistFetch(
    `/api/v1/appointment-types?status=ACTIVE&page=0&size=100`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Appointment types');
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

export async function fetchBookingDoctors(departmentId) {
  if (!isUuid(departmentId)) {
    throw new Error('Select a valid department before loading doctors.');
  }
  const response = await receptionistFetch(
    `/api/v1/doctors/booking-options?departmentId=${encodeURIComponent(departmentId)}`,
    { method: 'GET' }
  );
  const payload = await readApiResponse(response, 'Doctors');
  if (!Array.isArray(payload)) {
    throw new Error('Doctor list response was invalid.');
  }
  return payload;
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

