import { getSessionManager } from '../../../services/sessionManager';

async function request(path, options = {}) {
  const response = await getSessionManager('DOCTOR').apiFetch(path, {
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

export async function fetchPendingMedicalClearances() {
  const result = await request('/api/v1/discharges/medical-clearances/pending');
  return Array.isArray(result) ? result : [];
}

export function fetchMedicalClearanceDetails(admissionId) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/medical-clearance`);
}

export function decideMedicalClearance(admissionId, decision, remarks) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/medical-clearance/decision`, {
    method: 'POST',
    body: { decision, remarks },
  });
}

export function requestMedicalReReview(admissionId, remarks) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/medical-clearance/re-review`, {
    method: 'POST',
    body: { remarks },
  });
}

export function authorizeCoveringDoctor(admissionId, payload) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/medical-clearance/covering-doctors`, {
    method: 'POST',
    body: payload,
  });
}

export function revokeCoveringDoctor(admissionId, authorizationId, reason) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/medical-clearance/covering-doctors/${encodeURIComponent(authorizationId)}`, {
    method: 'DELETE',
    body: { reason },
  });
}
