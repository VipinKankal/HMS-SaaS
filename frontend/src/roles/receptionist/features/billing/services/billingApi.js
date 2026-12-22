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
    throw new Error(
      body?.message || body?.error?.message || `Request failed (${response.status}).`
    );
  }
  return body?.data ?? body;
}

async function fetchPage(path, options) {
  const result = await request(path, options);
  return result?.content ?? [];
}

async function fetchAllPages(pathForPage, options) {
  const records = [];
  let page = 0;
  let totalPages = 1;
  while (page < totalPages) {
    const result = await request(pathForPage(page), options);
    records.push(...(result?.content ?? []));
    totalPages = Number.isInteger(result?.totalPages) ? result.totalPages : page + 1;
    page += 1;
  }
  return records;
}

export function fetchPatientCharges(patientId, { signal } = {}) {
  return fetchAllPages((page) => {
    const params = new URLSearchParams({ patientId, page: String(page), size: '100' });
    return `/api/v1/patient-charges?${params}`;
  }, { ...(signal ? { signal } : {}) });
}

export function fetchPatientBills(patientId) {
  return fetchAllPages((page) => {
    const params = new URLSearchParams({ patientId, page: String(page), size: '100' });
    return `/api/v1/patient-bills?${params}`;
  });
}

export function fetchPatientFinancialSummary(patientId) {
  if (!patientId) throw new Error('A patient is required to load the financial summary.');
  return request(`/api/v1/patients/${encodeURIComponent(patientId)}/financial-summary`);
}

export function fetchPatientBill(billId) {
  return request(`/api/v1/patient-bills/${encodeURIComponent(billId)}`);
}

export function fetchAllPatientBills({ signal } = {}) {
  const params = new URLSearchParams({ page: '0', size: '1' });
  return request(`/api/v1/patient-bills?${params}`, { ...(signal ? { signal } : {}) });
}

export async function fetchBillingRecords({ signal } = {}) {
  return fetchAllPages((page) => {
    const params = new URLSearchParams({ page: String(page), size: '100' });
    return `/api/v1/patient-bills?${params}`;
  }, { ...(signal ? { signal } : {}) });
}

export function fetchPatientPayments(patientId, { signal } = {}) {
  return fetchAllPages((page) => {
    const params = new URLSearchParams(
      patientId
        ? { patientId, page: String(page), size: '100' }
        : { page: String(page), size: '100' }
    );
    return `/api/v1/patient-payments?${params}`;
  }, { ...(signal ? { signal } : {}) });
}

export function fetchPatientRefunds(patientId, { signal } = {}) {
  return fetchAllPages((page) => {
    const params = new URLSearchParams(
      patientId
        ? { patientId, page: String(page), size: '100' }
        : { page: String(page), size: '100' }
    );
    return `/api/v1/patient-refunds?${params}`;
  }, { ...(signal ? { signal } : {}) });
}

export function fetchPaymentMethods({ signal } = {}) {
  const params = new URLSearchParams({ status: 'ACTIVE', page: '0', size: '100' });
  return fetchPage(`/api/v1/payment-methods?${params}`, { ...(signal ? { signal } : {}) });
}

export function fetchServiceCatalog() {
  const params = new URLSearchParams({ status: 'ACTIVE', page: '0', size: '100' });
  return fetchPage(`/api/v1/service-masters?${params}`);
}

export function createPatientCharge(payload) {
  return request('/api/v1/patient-charges', { method: 'POST', body: payload });
}

export function createPatientBill(payload) {
  return request('/api/v1/patient-bills', { method: 'POST', body: payload });
}

export function issuePatientBill(billId) {
  return request(`/api/v1/patient-bills/${encodeURIComponent(billId)}/issue`, { method: 'POST' });
}

export function recordPatientPayment(billId, payload, idempotencyKey) {
  return request(`/api/v1/patient-bills/${encodeURIComponent(billId)}/payments`, {
    method: 'POST',
    body: payload,
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {},
  });
}

export function fetchPatientReceiptByPayment(paymentId) {
  return request(`/api/v1/patient-receipts/payment/${encodeURIComponent(paymentId)}`);
}

export function postAdmissionAccruedCharges(admissionId) {
  return request(`/api/v1/admissions/${encodeURIComponent(admissionId)}/billing/accrue`, {
    method: 'POST',
  });
}
