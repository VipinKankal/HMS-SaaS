import { apiFetch } from '../../../../../services/apiClient';
import { getSessionManager } from '../../../../../services/sessionManager';

const admissionRequests = new Map();

async function request(path, options = {}, sessionRole) {
  const sessionManager = sessionRole ? getSessionManager(sessionRole) : null;
  const fetch = sessionManager ? sessionManager.apiFetch.bind(sessionManager) : apiFetch;
  const response = await fetch(path, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...options.headers,
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const error = new Error(
      body?.message || body?.error?.message || `Request failed (${response.status}).`
    );
    error.code = body?.error?.code;
    throw error;
  }
  return body && Object.prototype.hasOwnProperty.call(body, 'data') ? body.data : body;
}

function pagePath(path, { page = 0, size = 100, patientId, status } = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (patientId) params.set('patientId', patientId);
  if (status) params.set('status', status);
  return `${path}?${params}`;
}

async function fetchPage(path, query, sessionRole, options = {}) {
  const result = await request(pagePath(path, query), options, sessionRole);
  if (!Array.isArray(result?.content)
    || !Number.isInteger(result.totalPages)
    || !Number.isInteger(result.totalElements)) {
    throw new Error('The IPD census response has invalid pagination metadata.');
  }
  return result;
}

async function fetchAllPages(fetchPageForResource, filters, sessionRole, options = {}) {
  const firstPage = await fetchPageForResource({ ...filters, page: 0 }, sessionRole, options);
  const content = [...firstPage.content];
  for (let page = 1; page < firstPage.totalPages; page += 1) {
    const result = await fetchPageForResource({ ...filters, page }, sessionRole, options);
    content.push(...result.content);
  }
  return {
    content,
    totalElements: firstPage.totalElements,
    totalPages: firstPage.totalPages,
  };
}

export function fetchBedsPage(query = {}, sessionRole, options = {}) {
  return fetchPage('/api/v1/beds', query, sessionRole, options);
}

export function fetchAdmissionsPage(query = {}, sessionRole, options = {}) {
  return fetchPage('/api/v1/admissions', query, sessionRole, options);
}

export function fetchAllBeds(sessionRole, options = {}) {
  return fetchAllPages(fetchBedsPage, { size: 100 }, sessionRole, options);
}

export function fetchAllAdmissions(sessionRole, status = 'ADMITTED', options = {}) {
  const key = `${sessionRole || ''}:${status}`;
  const { signal } = options;
  if (signal?.aborted) return Promise.reject(signal.reason || new DOMException('Aborted', 'AbortError'));

  let entry = admissionRequests.get(key);
  if (!entry) {
    const controller = new AbortController();
    entry = {
      controller,
      subscribers: 0,
      promise: fetchAllPages(
        fetchAdmissionsPage,
        { status, size: 100 },
        sessionRole,
        { ...options, signal: controller.signal },
      ),
    };
    admissionRequests.set(key, entry);
    entry.promise.then(
      () => {
        if (admissionRequests.get(key) === entry) admissionRequests.delete(key);
      },
      () => {
        if (admissionRequests.get(key) === entry) admissionRequests.delete(key);
      },
    );
  }

  return new Promise((resolve, reject) => {
    entry.subscribers += 1;
    let settled = false;
    const release = () => {
      if (settled) return;
      settled = true;
      signal?.removeEventListener('abort', onAbort);
      entry.subscribers -= 1;
    };
    const onAbort = () => {
      release();
      reject(signal.reason || new DOMException('Aborted', 'AbortError'));
      if (entry.subscribers === 0 && admissionRequests.get(key) === entry) {
        admissionRequests.delete(key);
        entry.controller.abort();
      }
    };

    signal?.addEventListener('abort', onAbort, { once: true });
    entry.promise.then(
      (result) => {
        if (settled) return;
        release();
        resolve(result);
      },
      (failure) => {
        if (settled) return;
        release();
        reject(failure);
      },
    );
  });
}

export async function fetchBeds(sessionRole) {
  const params = new URLSearchParams({ page: '0', size: '200' });
  const result = await request(`/api/v1/beds?${params}`, {}, sessionRole);
  return result?.content ?? [];
}

export async function fetchAvailableBeds(sessionRole, options = {}) {
  const result = await fetchAllPages(
    (query, role, requestOptions) => fetchPage('/api/v1/beds/available', query, role, requestOptions),
    { size: 100 },
    sessionRole,
    options,
  );
  return result.content;
}

export async function fetchAdmissionTypes(sessionRole) {
  const result = await fetchAllPages(
    (query, role) => fetchPage('/api/v1/admission-types', { ...query, status: 'ACTIVE' }, role),
    { size: 100 },
    sessionRole,
  );
  return result.content;
}

export async function fetchAdmissionTypeOptions(sessionRole, options = {}) {
  const result = await request('/api/v1/admission-types/options', options, sessionRole);
  if (!Array.isArray(result)
    || result.some((option) => typeof option?.code !== 'string' || typeof option?.label !== 'string')) {
    throw new Error('The admission type options response is invalid.');
  }
  return result;
}

export async function searchPatients(query, sessionRole) {
  const params = new URLSearchParams({ q: query, page: '0', size: '20' });
  const result = await request(`/api/v1/patients?${params}`, {}, sessionRole);
  return result?.content ?? [];
}

export function fetchPatient(patientId, sessionRole, options = {}) {
  return request(`/api/v1/patients/${encodeURIComponent(patientId)}`, options, sessionRole);
}

export async function fetchEligibleDoctors(sessionRole, options = {}) {
  const result = await request('/api/v1/doctors/booking-options', options, sessionRole);
  if (!Array.isArray(result)) {
    throw new Error('The eligible doctor response is invalid.');
  }
  return result;
}

export function fetchBed(bedId, sessionRole) {
  return request(`/api/v1/beds/${encodeURIComponent(bedId)}`, {}, sessionRole);
}

export function fetchRoom(roomId, sessionRole) {
  return request(`/api/v1/rooms/${encodeURIComponent(roomId)}`, {}, sessionRole);
}

export function fetchActiveBedAssignment(admissionId, sessionRole, options = {}) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-assignment`, options, sessionRole);
}

export async function fetchBedTransferHistory(admissionId, sessionRole, options = {}) {
  const result = await request(
    `/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-transfer-history`,
    options,
    sessionRole,
  );
  if (!Array.isArray(result)) {
    throw new Error('The bed transfer history response is invalid.');
  }
  return result;
}

export function transferBed(admissionId, payload, sessionRole) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/bed-transfer`, {
    method: 'POST',
    body: payload,
  }, sessionRole);
}

export function fetchEffectiveAdmissionPricing(sessionRole) {
  return request('/api/v1/ipd-pricing/admission', {}, sessionRole);
}

export function fetchEffectiveBedPricing(bedId, sessionRole) {
  return request(`/api/v1/ipd-pricing/beds/${encodeURIComponent(bedId)}`, {}, sessionRole);
}

export async function fetchAdmissions(query = {}, sessionRole) {
  const result = await fetchAdmissionsPage(query, sessionRole);
  return result?.content ?? [];
}

export function createAdmission(payload, sessionRole) {
  return request('/api/v1/admissions', { method: 'POST', body: payload }, sessionRole);
}

export function createDischarge(admissionId, payload, sessionRole) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge`, {
    method: 'POST',
    body: payload,
  }, sessionRole);
}

export function fetchDischargeWorkflow(admissionId, sessionRole) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/discharge/workflow`, {}, sessionRole);
}

export function fetchAdmissionBillingLedger(admissionId, sessionRole, options = {}) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/billing/ledger`, options, sessionRole);
}

export function fetchAdmissionBillingReconciliation(admissionId, sessionRole) {
  return request(
    `/api/v1/admissions/${encodeURIComponent(admissionId)}/billing/reconciliation`,
    {},
    sessionRole,
  );
}

export async function fetchAdmissionBedStayRates(admissionId, sessionRole, options = {}) {
  const result = await request(
    `/api/v1/admissions/${encodeURIComponent(admissionId)}/billing/bed-stay-rates`,
    options,
    sessionRole,
  );
  if (!result || typeof result !== 'object' || Array.isArray(result)
    || Object.values(result).some((amount) => !Number.isFinite(Number(amount)) || Number(amount) < 0)) {
    throw new Error('The bed stay charges response is invalid.');
  }
  return result;
}

export function fetchAdmissionBillingPreview(admissionId, sessionRole, options = {}) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/billing/preview`, options, sessionRole);
}

export function finalizeDischarge(dischargeId, sessionRole) {
  return request(`/api/v1/discharges/${encodeURIComponent(dischargeId)}/finalize`, {
    method: 'POST',
  }, sessionRole);
}
