import { getSessionManager } from '../../../../../services/sessionManager';
import { getReceptionistContext } from '../../appointments/services/appointmentApi';
import { fetchAllAdmissions, fetchEligibleDoctors } from '../../ipd/services/ipdApi';
import { fetchGenderMasters, fetchPatientDirectory } from '../../patients/services/patientApi';
import { servicePricingApi } from '../../../../hospital-owner/services/api/services-pricing/servicePricingApi';

async function createOrder(path, payload, idempotencyKey) {
  const response = await getSessionManager('RECEPTIONIST').apiFetch(path, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': idempotencyKey,
    },
    body: JSON.stringify(payload),
  });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.message || body?.error?.message || `Request failed (${response.status}).`
    );
  }
  return body?.data ?? body;
}

function priceOf(row) {
  if (
    row.status !== 'ACTIVE' ||
    row.current_price == null ||
    row.pricing_status === 'PRICING_PENDING'
  ) {
    return null;
  }
  const price = Number(row.current_price);
  return Number.isFinite(price) && price >= 0 ? price : null;
}

export async function fetchBookableServices(type, branchId, options = {}) {
  const response =
    type === 'LAB'
      ? await servicePricingApi.getLaboratoryPricing(branchId, '', options)
      : await servicePricingApi.getRadiologyPricing(branchId, '', options);
  if (response?.success === false)
    throw new Error(response.message || 'Service pricing could not be loaded.');
  const rows = response?.data ?? response;
  if (!Array.isArray(rows)) throw new Error('The service pricing catalog response was invalid.');
  return rows.flatMap((row) => {
    const price = priceOf(row);
    if (price == null) return [];
    return [
      {
        id: row.id,
        name: row.name,
        code: row.code,
        price,
        category: row.category_name ?? row.category ?? '',
        sampleType: row.sample_type_name ?? '',
        modality: row.modality ?? '',
        bodyPart: row.body_part ?? '',
      },
    ];
  });
}

export function searchBookingPatients(query, { signal } = {}) {
  return fetchPatientDirectory({ query, status: 'ACTIVE', size: 8, signal });
}

export async function fetchPatientOpdVisits(patientId, { signal } = {}) {
  const params = new URLSearchParams({ patientId, page: '0', size: '100' });
  const response = await getSessionManager('RECEPTIONIST').apiFetch(`/api/v1/opd-visits?${params}`, {
    signal,
  });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.message || body?.error?.message || `OPD visits request failed (${response.status}).`
    );
  }
  const result = body?.data ?? body;
  return (result?.content ?? []).filter(
    (visit) =>
      visit.patientId === patientId &&
      ['REGISTERED', 'WAITING', 'IN_CONSULTATION'].includes(String(visit.status).toUpperCase())
  );
}

export function fetchBookingDoctors({ signal } = {}) {
  return fetchEligibleDoctors('RECEPTIONIST', { signal });
}

export {
  fetchGenderMasters,
  fetchAllAdmissions,
  getReceptionistContext,
};

export function createLaboratoryOrder(payload, idempotencyKey) {
  return createOrder('/api/v1/lab-orders', payload, idempotencyKey);
}

export function createRadiologyOrder(payload, idempotencyKey) {
  return createOrder('/api/v1/radiology/orders', payload, idempotencyKey);
}
