import { getSessionManager } from '../../../../../services/sessionManager';

async function request(path, options = {}, sessionRole = 'RECEPTIONIST') {
  const response = await getSessionManager(sessionRole).apiFetch(path, {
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

export async function fetchBeds(sessionRole = 'RECEPTIONIST') {
  const params = new URLSearchParams({ page: '0', size: '200' });
  const result = await request(`/api/v1/beds?${params}`, {}, sessionRole);
  return result?.content ?? [];
}

export async function fetchAvailableBeds(sessionRole = 'RECEPTIONIST') {
  const params = new URLSearchParams({ page: '0', size: '200' });
  const result = await request(`/api/v1/beds/available?${params}`, {}, sessionRole);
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

export function fetchPatient(patientId, sessionRole = 'RECEPTIONIST') {
  return request(`/api/v1/patients/${encodeURIComponent(patientId)}`, {}, sessionRole);
}

export function fetchBed(bedId, sessionRole = 'RECEPTIONIST') {
  return request(`/api/v1/beds/${encodeURIComponent(bedId)}`, {}, sessionRole);
}

export function fetchActiveBedAssignment(admissionId, sessionRole = 'RECEPTIONIST') {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-assignment`, {}, sessionRole);
}

export function transferBed(admissionId, payload, sessionRole = 'RECEPTIONIST') {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-transfer`, {
    method: 'POST',
    body: payload,
  }, sessionRole);
}

export function fetchEffectiveAdmissionPricing() {
  return request('/api/v1/ipd-pricing/admission');
}

export function fetchEffectiveBedPricing(bedId, sessionRole = 'RECEPTIONIST') {
  return request(`/api/v1/ipd-pricing/beds/${encodeURIComponent(bedId)}`, {}, sessionRole);
}

export async function fetchAdmissions({ patientId, status, page = 0, size = 100 } = {}, sessionRole = 'RECEPTIONIST') {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (patientId) params.set('patientId', patientId);
  if (status) params.set('status', status);
  const result = await request(`/api/v1/admissions?${params}`, {}, sessionRole);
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
