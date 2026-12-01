import { getSessionManager } from '../../../../../services/sessionManager';

async function request(path, options = {}) {
  const response = await getSessionManager('RECEPTIONIST').apiFetch(path, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...options.headers,
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || body?.error?.message || `Request failed (${response.status}).`);
  }
  return body && Object.prototype.hasOwnProperty.call(body, 'data') ? body.data : body;
}

export async function fetchBeds() {
  const params = new URLSearchParams({ page: '0', size: '200' });
  const result = await request(`/api/v1/beds?${params}`);
  return result?.content ?? [];
}

export async function fetchAvailableBeds() {
  const params = new URLSearchParams({ page: '0', size: '200' });
  const result = await request(`/api/v1/beds/available?${params}`);
  return result?.content ?? [];
}

export async function fetchAdmissionTypes() {
  const params = new URLSearchParams({ status: 'ACTIVE', page: '0', size: '100' });
  const result = await request(`/api/v1/admission-types?${params}`);
  return result?.content ?? [];
}

export async function searchPatients(query) {
  const params = new URLSearchParams({ q: query, page: '0', size: '20' });
  const result = await request(`/api/v1/patients?${params}`);
  return result?.content ?? [];
}

export function fetchPatient(patientId) {
  return request(`/api/v1/patients/${encodeURIComponent(patientId)}`);
}

export function fetchBed(bedId) {
  return request(`/api/v1/beds/${encodeURIComponent(bedId)}`);
}

export function fetchActiveBedAssignment(admissionId) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-assignment`);
}

export function transferBed(admissionId, payload) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-transfer`, {
    method: 'POST',
    body: payload,
  });
}

export function fetchEffectiveAdmissionPricing() {
  return request('/api/v1/ipd-pricing/admission');
}

export function fetchEffectiveBedPricing(bedId) {
  return request(`/api/v1/ipd-pricing/beds/${encodeURIComponent(bedId)}`);
}

export async function fetchAdmissions({ patientId, status, page = 0, size = 100 } = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (patientId) params.set('patientId', patientId);
  if (status) params.set('status', status);
  const result = await request(`/api/v1/admissions?${params}`);
  return result?.content ?? [];
}

export function createAdmission(payload) {
  return request('/api/v1/admissions', { method: 'POST', body: payload });
}

export function createDischarge(admissionId, payload) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge`, {
    method: 'POST',
    body: payload,
  });
}

export function fetchDischargeWorkflow(admissionId) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/workflow`);
}

export function finalizeDischarge(dischargeId) {
  return request(`/api/v1/discharges/${encodeURIComponent(dischargeId)}/finalize`, {
    method: 'POST',
  });
}
