import { roleApiFetch } from '../../../services/roleApiClient.js';

async function responseData(response) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const error = new Error(
      body?.error?.message || body?.message || `Doctor appointments request failed (${response.status}).`,
    );
    error.status = response.status;
    throw error;
  }
  const data = body?.data ?? body;
  return data?.content ?? data?.items ?? data;
}

export async function fetchDoctorAppointments(options = {}) {
  let appointments;
  try {
    const response = options.signal
      ? await roleApiFetch('DOCTOR', '/api/v1/appointments?page=0&size=100', { signal: options.signal })
      : await roleApiFetch('DOCTOR', '/api/v1/appointments?page=0&size=100');
    appointments = await responseData(response);
  } catch (error) {
    if (error.status === 404) return [];
    throw error;
  }
  if (!Array.isArray(appointments)) {
    throw new Error('Doctor appointments response was invalid.');
  }
  return appointments.map((item) => ({
    id: item.id,
    appointmentId: item.id,
    patientId: item.patientId,
    patientMrn: item.patientMrn,
    patientName: item.patientName,
    patientAge: item.patientAge,
    patientGender: item.patientGender,
    scheduledStartAt: item.scheduledStartAt,
    department: item.departmentName,
    time: item.scheduledStartAt
      ? new Date(item.scheduledStartAt).toLocaleTimeString('en-IN', {
          timeZone: 'Asia/Kolkata',
          hour: '2-digit',
          minute: '2-digit',
        })
      : '—',
    type: item.consultationType === 'FOLLOW_UP' ? 'Follow-up' : 'New consultation',
    consultationType: item.consultationType,
    consultationFee: item.consultationFee,
    currency: item.currency || 'INR',
    status: ({
      BOOKED: 'Upcoming',
      SCHEDULED: 'Upcoming',
      CONFIRMED: 'Upcoming',
      CHECKED_IN: 'Waiting',
      WAITING: 'Waiting',
      IN_CONSULTATION: 'In Consultation',
      COMPLETED: 'Completed',
      CANCELLED: 'Cancelled',
      NO_SHOW: 'Cancelled',
    })[item.status] || item.status,
    reason: item.reason || '',
    readOnlyFee: true,
  }));
}

async function consultationRequest(path, options) {
  const response = options
    ? await roleApiFetch('DOCTOR', path, options)
    : await roleApiFetch('DOCTOR', path);
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const error = new Error(
      body?.error?.message || body?.message || `Consultation request failed (${response.status}).`,
    );
    error.status = response.status;
    throw error;
  }
  return body?.data ?? body;
}

export function fetchDoctorConsultation(appointmentId, options) {
  return consultationRequest(
    `/api/v1/doctor/appointments/${encodeURIComponent(appointmentId)}/consultation`,
    options,
  );
}

export function startDoctorConsultation(appointmentId, options) {
  return consultationRequest(
    `/api/v1/doctor/appointments/${encodeURIComponent(appointmentId)}/start`,
    options ? { ...options, method: 'POST' } : { method: 'POST' },
  );
}

export function saveDoctorConsultationDraft(appointmentId, request) {
  return consultationRequest(
    `/api/v1/doctor/appointments/${encodeURIComponent(appointmentId)}/consultation`,
    { method: 'PUT', body: JSON.stringify(request) }
  );
}

export function completeDoctorConsultation(appointmentId) {
  return consultationRequest(
    `/api/v1/doctor/appointments/${encodeURIComponent(appointmentId)}/complete`,
    { method: 'POST' }
  );
}
