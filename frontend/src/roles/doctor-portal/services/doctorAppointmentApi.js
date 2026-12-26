import { doctorPortalGet } from './doctorPortalGet.js';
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

async function responsePage(response) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const error = new Error(
      body?.error?.message || body?.message || `Doctor appointments request failed (${response.status}).`,
    );
    error.status = response.status;
    throw error;
  }
  const data = body?.data ?? body;
  if (!data || !Array.isArray(data.content)) {
    throw new Error('Doctor appointments response was invalid.');
  }
  return data;
}

function mapAppointment(item) {
  return {
    id: item.id,
    rawStatus: item.status,
    appointmentId: item.id,
    appointmentNumber: item.appointmentNumber,
    patientId: item.patientId,
    patientMrn: item.patientMrn,
    patientPhone: item.patientPhone,
    patientName: item.patientName,
    patientAge: item.patientAge,
    patientGender: item.patientGender || 'Not recorded',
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
  };
}

export async function fetchDoctorAppointments(options = {}) {
  const response = await doctorPortalGet(
    '/api/v1/appointments?page=0&size=100',
    options.signal ? { signal: options.signal } : {},
  );
  const appointments = await responseData(response);
  if (!Array.isArray(appointments)) {
    throw new Error('Doctor appointments response was invalid.');
  }
  return appointments.map(mapAppointment);
}

export async function fetchDoctorAppointmentsPage({
  page = 1,
  size = 7,
  status,
  consultationType,
  query,
  signal,
} = {}) {
  const params = new URLSearchParams({ page: String(page - 1), size: String(size) });
  if (status) params.set('status', status);
  if (consultationType) params.set('consultationType', consultationType);
  if (query?.trim()) params.set('q', query.trim());
  const path = `/api/v1/doctor/portal/appointments?${params.toString()}`;
  try {
    const response = await doctorPortalGet(path, signal ? { signal } : {});
    const data = await responsePage(response);
    return {
      ...data,
      content: data.content.map(mapAppointment),
    };
  } catch (error) {
    if (error.status !== 404) throw error;
  }

  const appointments = await fetchDoctorAppointments({ signal });
  const term = String(query || '').trim().toLowerCase();
  const filtered = appointments.filter((item) => {
    if (status === 'WAITING' && item.status !== 'Waiting') return false;
    if (status === 'COMPLETED' && item.status !== 'Completed') return false;
    if (consultationType === 'FOLLOW_UP' && item.consultationType !== 'FOLLOW_UP') return false;
    if (consultationType === 'CONSULTATION' && item.consultationType === 'FOLLOW_UP') return false;
    if (term) {
      const searchable = [
        item.patientName,
        item.patientMrn,
        item.patientId,
        item.appointmentNumber,
        item.reason,
      ].filter(Boolean).join(' ').toLowerCase();
      if (!searchable.includes(term)) return false;
    }
    return true;
  });
  const pageIndex = Math.max(0, page - 1);
  const content = filtered.slice(pageIndex * size, (pageIndex + 1) * size);
  return {
    content,
    page: pageIndex,
    size,
    totalElements: filtered.length,
    totalPages: Math.max(1, Math.ceil(filtered.length / size)),
  };
}

async function parseConsultationResponse(response) {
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

async function consultationRequest(path, options) {
  const response = options
    ? await roleApiFetch('DOCTOR', path, options)
    : await roleApiFetch('DOCTOR', path);
  return parseConsultationResponse(response);
}

export function fetchDoctorConsultation(appointmentId, options) {
  // Deduplicate in-flight reads so a StrictMode effect replay triggers one server request.
  return doctorPortalGet(
    `/api/v1/doctor/appointments/${encodeURIComponent(appointmentId)}/consultation`,
    options,
  ).then(parseConsultationResponse);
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

export async function searchDoctorInvestigations(query, options) {
  const term = String(query || '').trim();
  const params = new URLSearchParams();
  if (term) params.set('q', term);
  if (options?.modality && options.modality !== 'ALL') {
    params.set('modality', options.modality);
  }
  params.set('page', String(options?.page ?? 1));
  params.set('size', String(options?.size ?? 5));
  const queryString = params.toString();
  const results = await consultationRequest(
    `/api/v1/doctor/investigations/search${queryString ? `?${queryString}` : ''}`,
    options?.signal ? { signal: options.signal } : undefined,
  );
  if (!results || !Array.isArray(results.items)
      || !Number.isInteger(results.returnedCount)
      || !Number.isInteger(results.totalCount)
      || typeof results.hasMore !== 'boolean') {
    throw new Error('Investigation catalog search response was invalid.');
  }
  return results;
}

export function completeDoctorConsultation(appointmentId, request) {
  return consultationRequest(
    `/api/v1/doctor/appointments/${encodeURIComponent(appointmentId)}/complete`,
    request === undefined
      ? { method: 'POST' }
      : { method: 'POST', body: JSON.stringify(request) }
  );
}
